package com.jarvis.ai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;

public class JarvisService extends Service {

    public static final String ACTION_UPDATE = "com.jarvis.ai.ACTION_UPDATE";
    public static final String ACTION_SPEAK = "com.jarvis.ai.ACTION_SPEAK";
    public static final String ACTION_PREVIEW_LOCAL = "com.jarvis.ai.ACTION_PREVIEW_LOCAL";
    public static final String ACTION_RUN_AGENT = "com.jarvis.ai.ACTION_RUN_AGENT";
    public static final String ACTION_EVENT = "com.jarvis.ai.EVENT";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_VOICE_NAME = "voice_name";
    public static final String EXTRA_EVENT_TYPE = "event_type";

    private static final String CHANNEL_ID = "jarvis_core_channel";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private PowerManager powerManager;
    private PowerManager.WakeLock wakeLock;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    private SpeechRecognizer recognizer;
    private boolean listeningActive = false;
    private boolean onDemandListening = false;
    private boolean awaitingCommandAfterWake = false;

    private WindowManager windowManager;
    private TextView statusPillView;
    private View quickBoxView;
    private TextView quickBoxOutput;
    private View agentBannerView;
    private TextView agentBannerText;
    private MiniReactorOrbView orbView;
    private final Runnable hidePillRunnable = this::hideStatusPill;

    @Override
    public void onCreate() {
        super.onCreate();
        RootShell.init(this);
        JarvisUi.initFonts(this);
        JarvisSfx.init(this);
        powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
        startForeground(101, buildNotification("J.A.R.V.I.S. Core Online"));
        GeminiTts.prewarm(this, "Yes, Sir?");

        AndroDiveEngine.setHudVisibilityDelegate(visible -> mainHandler.post(() -> {
            if (agentBannerView != null) {
                agentBannerView.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
            }
        }));
        AndroDiveEngine.setConfirmDelegate((title, detail, decision, latch) ->
            mainHandler.post(() -> showAndroDiveConfirmOverlay(title, detail, decision, latch))
        );
        syncAndroDiveMcp();

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int res = tts.setLanguage(Locale.UK);
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }
                try {
                    for (android.speech.tts.Voice v : tts.getVoices()) {
                        if (v.getLocale().getLanguage().equals("en") && !v.isNetworkConnectionRequired()
                            && (v.getName().contains("gb") || v.getName().contains("male") || v.getQuality() >= 400)) {
                            tts.setVoice(v);
                            break;
                        }
                    }
                } catch (Throwable ignored) {}
                tts.setPitch(0.92f);
                tts.setSpeechRate(1.05f);
                ttsReady = true;
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_SPEAK.equals(intent.getAction())) {
            String msg = intent.getStringExtra(EXTRA_TEXT);
            if (msg != null && !msg.isEmpty()) speak(msg);
        } else if (intent != null && ACTION_PREVIEW_LOCAL.equals(intent.getAction())) {
            String vName = intent.getStringExtra(EXTRA_VOICE_NAME);
            String msg = intent.getStringExtra(EXTRA_TEXT);
            previewLocalVoice(vName, msg);
        } else if (intent != null && ACTION_RUN_AGENT.equals(intent.getAction())) {
            String goal = intent.getStringExtra(EXTRA_TEXT);
            if (goal != null && !goal.isEmpty()) startAutonomousAgent(goal);
        } else {
            refreshState();
        }
        return START_STICKY;
    }

    private void refreshState() {
        String mode = JarvisPrefs.getWakeMode(this);
        updateWakeLock(JarvisPrefs.WAKE_ALWAYS_ON.equals(mode));
        updateFloatingOrb(JarvisPrefs.isOrbEnabled(this));

        String status = "Wake: " + mode + (JarvisPrefs.isOrbEnabled(this) ? " | Orb ON" : "");
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(101, buildNotification(status));

        if (JarvisPrefs.WAKE_OFF.equals(mode)) {
            if (!onDemandListening) stopWakeLoop();
        } else {
            startWakeLoop();
        }
    }

    private void updateWakeLock(boolean alwaysOn) {
        if (alwaysOn) {
            if (wakeLock == null && powerManager != null) {
                wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JarvisAI:AlwaysOnWake");
            }
            if (wakeLock != null && !wakeLock.isHeld()) {
                wakeLock.acquire();
            }
        } else {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        }
    }

    private void startWakeLoop() {
        if (listeningActive) return;
        listeningActive = true;
        scheduleNextListen(300);
    }

    private void stopWakeLoop() {
        listeningActive = false;
        mainHandler.removeCallbacksAndMessages(null);
        destroyRecognizer();
    }

    private void scheduleNextListen(long delayMs) {
        if (!listeningActive) return;
        mainHandler.postDelayed(() -> listenOnce(false), delayMs);
    }

    private void startOnDemandVoice() {
        if (onDemandListening) {
            onDemandListening = false;
            destroyRecognizer();
            setOrbColor("#00F0FF");
            hideStatusPill();
            return;
        }
        onDemandListening = true;
        setOrbColor("#00FFCC");
        showStatusPill("LISTENING...", "#00FFCC", 0);
        listenOnce(true);
    }

    private void listenOnce(boolean isOnDemand) {
        if (!isOnDemand && !listeningActive) return;
        if (!isOnDemand) {
            String mode = JarvisPrefs.getWakeMode(this);
            if (JarvisPrefs.WAKE_OFF.equals(mode)) {
                listeningActive = false;
                return;
            }
            if (JarvisPrefs.WAKE_SCREEN_ON.equals(mode) && powerManager != null && !powerManager.isInteractive()) {
                scheduleNextListen(1500);
                return;
            }
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            if (isOnDemand) {
                onDemandListening = false;
                setOrbColor("#00F0FF");
                showStatusPill("Speech unavailable", "#FF2A5F", 2500);
            } else {
                scheduleNextListen(5000);
            }
            return;
        }

        destroyRecognizer();
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onEvent(int eventType, Bundle params) {}

                @Override
                public void onError(int error) {
                    if (isOnDemand) {
                        onDemandListening = false;
                        setOrbColor("#00F0FF");
                        showStatusPill("No speech detected", "#FF2A5F", 2000);
                        destroyRecognizer();
                        return;
                    }
                    awaitingCommandAfterWake = false;
                    scheduleNextListen(error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ? 1200 : 700);
                }

                @Override
                public void onPartialResults(Bundle partialResults) {}

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (isOnDemand) {
                        onDemandListening = false;
                        destroyRecognizer();
                        if (list != null && !list.isEmpty()) {
                            String cmd = list.get(0);
                            setOrbColor("#38BDF8");
                            showStatusPill("PROCESSING: " + cmd, "#38BDF8", 0);
                            emitEvent("USER", cmd);
                            processCommandInBackground(cmd, true);
                        } else {
                            setOrbColor("#00F0FF");
                            hideStatusPill();
                        }
                        return;
                    }
                    if (list != null && !list.isEmpty()) {
                        handleHeardPhrase(list.get(0));
                    } else {
                        awaitingCommandAfterWake = false;
                        scheduleNextListen(500);
                    }
                }
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            String lang = JarvisPrefs.getVoiceLang(this);
            if (!"auto".equals(lang)) {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            }
            recognizer.startListening(intent);
        } catch (Throwable t) {
            if (isOnDemand) {
                onDemandListening = false;
                setOrbColor("#00F0FF");
                showStatusPill("Mic error", "#FF2A5F", 2000);
            } else {
                scheduleNextListen(2000);
            }
        }
    }

    private void handleHeardPhrase(String phrase) {
        String lower = phrase.toLowerCase(Locale.ROOT).trim();
        if (awaitingCommandAfterWake) {
            awaitingCommandAfterWake = false;
            processCommandInBackground(phrase, false);
            scheduleNextListen(1500);
            return;
        }

        String remainder = extractAfterWakeWord(lower);
        if (remainder != null) {
            if (remainder.isEmpty()) {
                awaitingCommandAfterWake = true;
                speak("Yes, Sir?");
                emitEvent("WAKE", "Wake word detected");
                scheduleNextListen(900);
            } else {
                emitEvent("USER", remainder);
                processCommandInBackground(remainder, false);
                scheduleNextListen(1500);
            }
        } else {
            scheduleNextListen(400);
        }
    }

    private String extractAfterWakeWord(String lower) {
                String[] wakes = {"pırtım", "pirtim", "hey pırt", "pırt", "pirt", "jarvis"};
        for (String w : wakes) {
            int idx = lower.indexOf(w);
            if (idx >= 0) {
                return lower.substring(idx + w.length()).replaceAll("^[,\\s]+", "").trim();
            }
        }
        return null;
    }

    private void processCommandInBackground(String cmdText, boolean fromOverlay) {
        new Thread(() -> {
            String offline = RootShell.tryOfflineCommand(this, cmdText);
            if (offline != null) {
                emitEvent("JARVIS", offline);
                if (JarvisPrefs.isVoiceReplyEnabled(this)) speak(offline);
                mainHandler.post(() -> {
                    setOrbColor("#00F0FF");
                    if (fromOverlay) showStatusPill(offline, "#00F0FF", 4500);
                    appendQuickBoxOutput("JARVIS: " + offline);
                });
                return;
            }
            GeminiBrain.BrainResponse resp = GeminiBrain.ask(this, cmdText);
            if (resp.isAgentMode) {
                String goal = (resp.agentGoal != null && !resp.agentGoal.isEmpty()) ? resp.agentGoal : cmdText;
                if (JarvisPrefs.isVoiceReplyEnabled(this) && !resp.reply.isEmpty()) speak(resp.reply);
                mainHandler.post(() -> {
                    hideQuickCommandBox();
                    hideStatusPill();
                    startAutonomousAgent(goal);
                });
                return;
            }
            StringBuilder fullReply = new StringBuilder(resp.reply);
            if (!resp.commands.isEmpty() && !resp.requiresConfirm) {
                for (String c : resp.commands) {
                    if (JarvisPrefs.isSafetyShieldEnabled(this) && RootShell.isDangerousCommand(c)) {
                        fullReply.append("\n[Blocked dangerous command: ").append(c).append("]");
                    } else {
                        RootShell.ExecResult r = RootShell.exec(c, 8000);
                        String out = r.combined();
                        if (!out.isEmpty()) fullReply.append("\n").append(out);
                    }
                }
            } else if (resp.requiresConfirm && !resp.commands.isEmpty()) {
                fullReply.append("\n[Open J.A.R.V.I.S. HUD to confirm dangerous command]");
            }
            String outMsg = fullReply.toString();
            emitEvent("JARVIS", outMsg);
            if (JarvisPrefs.isVoiceReplyEnabled(this)) speak(resp.reply);
            mainHandler.post(() -> {
                setOrbColor("#00F0FF");
                if (fromOverlay) showStatusPill(resp.reply, "#00F0FF", 5000);
                appendQuickBoxOutput("JARVIS: " + outMsg);
            });
        }).start();
    }

    private void startAutonomousAgent(String goal) {
        setOrbColor("#A855F7");
        showAgentBanner("ANDRODIVE: Initializing...");
        ScreenAgent.runTask(this, goal, new ScreenAgent.AgentListener() {
            @Override
            public void onStep(int step, int maxSteps, String status) {
                String msg = "ANDRODIVE [" + step + "/" + maxSteps + "] " + status;
                mainHandler.post(() -> showAgentBanner(msg));
                emitEvent("AGENT", msg);
            }

            @Override
            public void onFinished(String finalReply) {
                mainHandler.post(() -> {
                    hideAgentBanner();
                    setOrbColor("#00F0FF");
                    showStatusPill(finalReply, "#00F0FF", 5000);
                });
                emitEvent("JARVIS", finalReply);
                if (JarvisPrefs.isVoiceReplyEnabled(JarvisService.this)) speak(finalReply);
            }
        });
    }

    private void showAgentBanner(String text) {
        if (windowManager == null || !android.provider.Settings.canDrawOverlays(this)) return;
        if (agentBannerView == null) {
            LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor("#F00C1220"));
            bg.setStroke(dp(1), Color.parseColor("#2A3B5E"));
            bg.setCornerRadius(dp(18));
            bar.setBackground(bg);
            bar.setPadding(dp(14), dp(7), dp(8), dp(7));

            agentBannerText = new TextView(this);
            agentBannerText.setTextColor(JarvisUi.TEXT_PRI);
            agentBannerText.setTextSize(11.5f);
            agentBannerText.setTypeface(JarvisUi.fontSemiBold(this));
            agentBannerText.setMaxWidth(dp(220));
            bar.addView(agentBannerText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button stopBtn = makeBoxBtn("STOP", "#F43F5E", "#F43F5E", "#FFFFFF");
            stopBtn.setTypeface(JarvisUi.fontBold(this));
            stopBtn.setOnClickListener(v -> {
                ScreenAgent.stop();
                hideAgentBanner();
                setOrbColor("#00F0FF");
            });
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(52), dp(28));
            sLp.leftMargin = dp(8);
            bar.addView(stopBtn, sLp);

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            );
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = dp(44);
            try {
                windowManager.addView(bar, lp);
                agentBannerView = bar;
            } catch (Throwable t) {
                return;
            }
        }
        if (agentBannerText != null) agentBannerText.setText(text);
    }

    private void hideAgentBanner() {
        if (agentBannerView != null && windowManager != null) {
            try { windowManager.removeView(agentBannerView); } catch (Throwable ignored) {}
            agentBannerView = null;
            agentBannerText = null;
        }
    }

    private void emitEvent(String type, String text) {
        Intent i = new Intent(ACTION_EVENT);
        i.setPackage(getPackageName());
        i.putExtra(EXTRA_EVENT_TYPE, type);
        i.putExtra(EXTRA_TEXT, text);
        sendBroadcast(i);
    }

    private void previewLocalVoice(String voiceName, String text) {
        if (!ttsReady || tts == null) return;
        GeminiTts.stop();
        try {
            if (voiceName != null && !voiceName.isEmpty()) {
                for (android.speech.tts.Voice v : tts.getVoices()) {
                    if (voiceName.equals(v.getName())) {
                        tts.setVoice(v);
                        break;
                    }
                }
            }
            tts.setPitch(0.94f);
            tts.setSpeechRate(1.02f);
            tts.speak(text != null ? text : "All systems online.", TextToSpeech.QUEUE_FLUSH, null, "jarvis_prev");
        } catch (Throwable ignored) {}
    }

    private void speak(String text) {
        GeminiTts.speakAsync(this, text, () -> {
            if (ttsReady && tts != null) {
                try {
                    boolean isBn = GeminiTts.containsBangla(text);
                    String targetName = isBn ? JarvisPrefs.getLocalBnVoice(this) : JarvisPrefs.getLocalEnVoice(this);
                    boolean applied = false;
                    if (!targetName.isEmpty()) {
                        for (android.speech.tts.Voice v : tts.getVoices()) {
                            if (targetName.equals(v.getName())) {
                                tts.setVoice(v);
                                applied = true;
                                break;
                            }
                        }
                    }
                    if (!applied) {
                        tts.setLanguage(isBn ? new Locale("bn", "BD") : Locale.UK);
                    }
                } catch (Throwable ignored) {}
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_utt");
            }
        });
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try { recognizer.destroy(); } catch (Throwable ignored) {}
            recognizer = null;
        }
    }

    private void setOrbColor(String hex) {
        mainHandler.post(() -> {
            if (orbView == null) return;
            orbView.setAccent(Color.parseColor(hex));
        });
    }

    private void showStatusPill(String text, String strokeHex, long autoHideMs) {
        mainHandler.removeCallbacks(hidePillRunnable);
        if (windowManager == null || !android.provider.Settings.canDrawOverlays(this)) return;

        if (statusPillView == null) {
            TextView tv = new TextView(this);
            tv.setTextColor(JarvisUi.TEXT_PRI);
            tv.setTextSize(12f);
            tv.setTypeface(JarvisUi.fontSemiBold(this));
            tv.setPadding(dp(16), dp(9), dp(16), dp(9));
            tv.setMaxWidth(dp(290));
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            );
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.y = dp(48);
            try {
                windowManager.addView(tv, lp);
                statusPillView = tv;
            } catch (Throwable t) {
                return;
            }
        }
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor("#F00C1220"));
        gd.setStroke(dp(1), Color.parseColor(strokeHex));
        gd.setCornerRadius(dp(20));
        statusPillView.setBackground(gd);
        statusPillView.setText(text);

        if (autoHideMs > 0) {
            mainHandler.postDelayed(hidePillRunnable, autoHideMs);
        }
    }

    private void hideStatusPill() {
        if (statusPillView != null && windowManager != null) {
            try { windowManager.removeView(statusPillView); } catch (Throwable ignored) {}
            statusPillView = null;
        }
    }

    private void showQuickCommandBox() {
        if (quickBoxView != null || windowManager == null || !android.provider.Settings.canDrawOverlays(this)) return;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F50C1220"));
        bg.setStroke(dp(1), Color.parseColor("#24314D"));
        bg.setCornerRadius(dp(22));
        box.setBackground(bg);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        // Top bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S. Quick Command");
        title.setTextColor(JarvisUi.TEXT_PRI);
        title.setTextSize(14f);
        title.setTypeface(JarvisUi.fontBold(this));
        top.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button hudBtn = makeBoxBtn("HUD", "#131B2E", "#24314D", "#38BDF8");
        hudBtn.setTypeface(JarvisUi.fontSemiBold(this));
        hudBtn.setOnClickListener(v -> {
            hideQuickCommandBox();
            Intent launch = new Intent(JarvisService.this, MainActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(launch);
        });
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(54), dp(32));
        hLp.rightMargin = dp(6);
        top.addView(hudBtn, hLp);

        Button closeBtn = makeBoxBtn("✕", "#28111D", "#4C1D30", "#FDA4AF");
        closeBtn.setTypeface(JarvisUi.fontBold(this));
        closeBtn.setOnClickListener(v -> hideQuickCommandBox());
        top.addView(closeBtn, new LinearLayout.LayoutParams(dp(38), dp(32)));
        box.addView(top);

        // Quick Action Row
        LinearLayout qRow = new LinearLayout(this);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qRowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        qRowLp.topMargin = dp(8);

        Button scanBtn = makeBoxBtn("SCAN", "#0A1128", "#A855F7", "#A855F7");
        scanBtn.setOnClickListener(v -> {
            appendQuickBoxOutput("Scanning current screen...");
            new Thread(() -> {
                String fg = ScreenVision.getForegroundApp();
                java.util.List<String> els = ScreenVision.dumpUiElements();
                StringBuilder sum = new StringBuilder("App: " + fg + "\nElements: " + els.size());
                for (int idx = 0; idx < Math.min(8, els.size()); idx++) {
                    sum.append("\n").append(els.get(idx));
                }
                GeminiBrain.BrainResponse r = GeminiBrain.ask(this, "Briefly summarize what is on my screen right now based on these UI elements:\n" + sum.toString());
                mainHandler.post(() -> appendQuickBoxOutput("SCREEN: " + r.reply));
                if (JarvisPrefs.isVoiceReplyEnabled(this)) speak(r.reply);
            }).start();
        });
        qRow.addView(scanBtn, new LinearLayout.LayoutParams(0, dp(28), 1f));

        Button wifiBtn = makeBoxBtn("WIFI", "#0A1128", "#0077FF", "#00F0FF");
        wifiBtn.setOnClickListener(v -> processCommandInBackground("wifi on", false));
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(0, dp(28), 1f);
        wLp.leftMargin = dp(6);
        qRow.addView(wifiBtn, wLp);

        Button torchBtn = makeBoxBtn("TORCH", "#0A1128", "#0077FF", "#00F0FF");
        torchBtn.setOnClickListener(v -> processCommandInBackground("torch on", false));
        qRow.addView(torchBtn, wLp);

        Button boostBtn = makeBoxBtn("BOOST", "#0A1128", "#00FF9D", "#00FF9D");
        boostBtn.setOnClickListener(v -> {
            appendQuickBoxOutput("Trimming background caches...");
            new Thread(() -> {
                RootShell.exec("am kill-all && sync && echo 3 > /proc/sys/vm/drop_caches", 5000);
                mainHandler.post(() -> appendQuickBoxOutput("JARVIS: Background RAM optimized, Sir."));
                if (JarvisPrefs.isVoiceReplyEnabled(this)) speak("Background memory optimized, Sir.");
            }).start();
        });
        qRow.addView(boostBtn, wLp);
        box.addView(qRow, qRowLp);

        // Mini output area
        ScrollView outScroll = new ScrollView(this);
        quickBoxOutput = new TextView(this);
        quickBoxOutput.setTextColor(Color.parseColor("#94A3B8"));
        quickBoxOutput.setTextSize(12f);
        quickBoxOutput.setTypeface(Typeface.MONOSPACE);
        quickBoxOutput.setLineSpacing(3f, 1.12f);
        quickBoxOutput.setText("Ready, Sir. Type any command.");
        quickBoxOutput.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b != ob) outScroll.post(() -> outScroll.smoothScrollTo(0, b));
        });
        outScroll.addView(quickBoxOutput);
        LinearLayout.LayoutParams outLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(100));
        outLp.topMargin = dp(8);
        box.addView(outScroll, outLp);

        // Input row
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(8);

        EditText et = new EditText(this);
        et.setHint("Message J.A.R.V.I.S...");
        et.setHintTextColor(JarvisUi.TEXT_MUTED);
        et.setTextColor(JarvisUi.TEXT_PRI);
        et.setTextSize(13.5f);
        et.setTypeface(JarvisUi.fontMedium(this));
        GradientDrawable etBg = new GradientDrawable();
        etBg.setColor(JarvisUi.SURFACE_ALT);
        etBg.setStroke(dp(1), JarvisUi.HAIRLINE);
        etBg.setCornerRadius(dp(14));
        et.setBackground(etBg);
        et.setPadding(dp(12), dp(9), dp(12), dp(9));
        et.setSingleLine(true);
        et.setImeOptions(EditorInfo.IME_ACTION_SEND);
        row.addView(et, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Runnable submit = () -> {
            String cmd = et.getText().toString().trim();
            if (cmd.isEmpty()) return;
            et.setText("");
            appendQuickBoxOutput("YOU: " + cmd);
            emitEvent("USER", cmd);
            processCommandInBackground(cmd, false);
        };
        et.setOnEditorActionListener((v, actionId, e) -> { submit.run(); return true; });

        Button runBtn = makeBoxBtn("RUN", "#00F0FF", "#00F0FF", "#050814");
        runBtn.setOnClickListener(v -> submit.run());
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(dp(56), dp(38));
        rLp.leftMargin = dp(6);
        row.addView(runBtn, rLp);

        box.addView(row, rowLp);

        int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.90f);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
        lp.y = dp(90);
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE;

        try {
            windowManager.addView(box, lp);
            quickBoxView = box;
            et.requestFocus();
        } catch (Throwable ignored) {}
    }

    private void appendQuickBoxOutput(String line) {
        if (quickBoxOutput == null) return;
        String cur = quickBoxOutput.getText().toString();
        if ("Ready, Sir. Type any command.".equals(cur)) cur = "";
        quickBoxOutput.setText((cur.isEmpty() ? "" : cur + "\n\n") + line);
    }

    private void hideQuickCommandBox() {
        if (quickBoxView != null && windowManager != null) {
            try { windowManager.removeView(quickBoxView); } catch (Throwable ignored) {}
            quickBoxView = null;
            quickBoxOutput = null;
        }
    }

    private Button makeBoxBtn(String label, String fillHex, String strokeHex, String textHex) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.parseColor(textHex));
        b.setTextSize(11f);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setPadding(0, 0, 0, 0);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setStroke(dp(1), Color.parseColor(strokeHex));
        gd.setCornerRadius(dp(8));
        b.setBackground(gd);
        return b;
    }

    private void updateFloatingOrb(boolean show) {
        if (!show) {
            if (orbView != null && windowManager != null) {
                try { windowManager.removeView(orbView); } catch (Throwable ignored) {}
                orbView = null;
            }
            hideStatusPill();
            hideQuickCommandBox();
            return;
        }
        if (orbView != null || windowManager == null) return;
        if (!android.provider.Settings.canDrawOverlays(this)) return;

        MiniReactorOrbView orb = new MiniReactorOrbView(this);

        int size = dp(56);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 30;
        lp.y = 350;

        orb.setOnTouchListener(new View.OnTouchListener() {
            private int initX, initY;
            private float touchX, touchY;
            private boolean moved;
            private boolean longTriggered;
            private long lastTapTime = 0;
            private boolean torchOn = false;
            private final Runnable singleTapTask = () -> startOnDemandVoice();
            private final Runnable longPressTask = () -> {
                if (!moved) {
                    longTriggered = true;
                    showQuickCommandBox();
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX = lp.x; initY = lp.y;
                        touchX = e.getRawX(); touchY = e.getRawY();
                        moved = false;
                        longTriggered = false;
                        mainHandler.postDelayed(longPressTask, 450);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - touchX);
                        int dy = (int) (e.getRawY() - touchY);
                        if (Math.abs(dx) > 12 || Math.abs(dy) > 12) {
                            moved = true;
                            mainHandler.removeCallbacks(longPressTask);
                        }
                        lp.x = initX + dx;
                        lp.y = initY + dy;
                        windowManager.updateViewLayout(orb, lp);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        mainHandler.removeCallbacks(longPressTask);
                        if (!moved && !longTriggered) {
                            long now = System.currentTimeMillis();
                            if (now - lastTapTime < 280) {
                                mainHandler.removeCallbacks(singleTapTask);
                                lastTapTime = 0;
                                String dtAct = JarvisPrefs.getOrbDoubleTapAction(JarvisService.this);
                                if (JarvisPrefs.DOUBLE_TAP_TORCH.equals(dtAct)) {
                                    torchOn = !torchOn;
                                    RootShell.setTorch(JarvisService.this, torchOn);
                                    showStatusPill(torchOn ? "TORCH ON" : "TORCH OFF", "#00F0FF", 1800);
                                } else if (JarvisPrefs.DOUBLE_TAP_HUD.equals(dtAct)) {
                                    Intent launch = new Intent(JarvisService.this, MainActivity.class);
                                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                    startActivity(launch);
                                } else {
                                    showQuickCommandBox();
                                }
                            } else {
                                lastTapTime = now;
                                mainHandler.postDelayed(singleTapTask, 290);
                            }
                        }
                        return true;
                }
                return false;
            }
        });

        try {
            windowManager.addView(orb, lp);
            orbView = orb;
        } catch (Throwable ignored) {}
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void createNotificationChannel() {
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "J.A.R.V.I.S. Core", NotificationManager.IMPORTANCE_LOW);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.createNotificationChannel(ch);
    }

    private Notification buildNotification(String text) {
        Intent i = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("J.A.R.V.I.S. // ROOT AI")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pi)
            .setOngoing(true)
            .build();
    }

    private void syncAndroDiveMcp() {
        if (JarvisPrefs.isAndroDiveMcpEnabled(this)) {
            AndroDiveMcpServer.start(this);
        } else {
            AndroDiveMcpServer.stop();
        }
    }

    private void showAndroDiveConfirmOverlay(String title, String detail, AtomicBoolean decision, CountDownLatch latch) {
        if (windowManager == null || !android.provider.Settings.canDrawOverlays(this)) {
            decision.set(false);
            latch.countDown();
            return;
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F70C1220"));
        bg.setStroke(dp(1), Color.parseColor("#F59E0B"));
        bg.setCornerRadius(dp(22));
        card.setBackground(bg);

        TextView tTv = new TextView(this);
        tTv.setText("AndroDive Safety Gate");
        tTv.setTextColor(JarvisUi.AMBER);
        tTv.setTextSize(15f);
        tTv.setTypeface(JarvisUi.fontBold(this));
        card.addView(tTv);

        TextView dTv = new TextView(this);
        dTv.setText(title + "\n" + detail);
        dTv.setTextColor(JarvisUi.TEXT_PRI);
        dTv.setTextSize(13f);
        dTv.setTypeface(JarvisUi.fontMedium(this));
        dTv.setPadding(0, dp(8), 0, dp(16));
        card.addView(dTv);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button cancelBtn = makeBoxBtn("CANCEL", "#220A14", "#FF3366", "#FF3366");
        Button confirmBtn = makeBoxBtn("CONFIRM", "#00E5FF", "#00E5FF", "#060A17");
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        bLp.rightMargin = dp(8);
        row.addView(cancelBtn, bLp);
        row.addView(confirmBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        card.addView(row);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            dp(300),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        );
        lp.gravity = Gravity.CENTER;

        cancelBtn.setOnClickListener(v -> {
            decision.set(false);
            try { windowManager.removeView(card); } catch (Throwable ignored) {}
            latch.countDown();
        });
        confirmBtn.setOnClickListener(v -> {
            decision.set(true);
            try { windowManager.removeView(card); } catch (Throwable ignored) {}
            latch.countDown();
        });

        try {
            windowManager.addView(card, lp);
        } catch (Throwable t) {
            decision.set(false);
            latch.countDown();
        }
    }

    @Override
    public void onDestroy() {
        stopWakeLoop();
        updateWakeLock(false);
        updateFloatingOrb(false);
        AndroDiveMcpServer.stop();
        AndroDiveEngine.closePersistent();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private static final class MiniReactorOrbView extends View {
        private int accent = Color.parseColor("#00E5FF");
        private float angle = 0f;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF oval = new android.graphics.RectF();

        MiniReactorOrbView(android.content.Context ctx) {
            super(ctx);
        }

        void setAccent(int color) {
            this.accent = color;
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - 4f;
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(Color.parseColor("#E6060B18"));
            c.drawCircle(cx, cy, r, p);

            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setStrokeWidth(4.5f);
            p.setColor(accent);
            oval.set(cx - r + 4, cy - r + 4, cx + r - 4, cy + r - 4);
            c.drawArc(oval, angle, 110, false, p);
            c.drawArc(oval, angle + 180, 110, false, p);

            p.setStrokeWidth(3f);
            p.setColor(Color.parseColor("#8838BDF8"));
            oval.set(cx - r * 0.62f, cy - r * 0.62f, cx + r * 0.62f, cy + r * 0.62f);
            c.drawArc(oval, -angle * 1.4f, 140, false, p);
            c.drawArc(oval, -angle * 1.4f + 200, 90, false, p);

            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(accent);
            c.drawCircle(cx, cy, r * 0.24f, p);
            p.setColor(Color.WHITE);
            c.drawCircle(cx, cy, r * 0.11f, p);

            angle = (angle + 2.5f) % 360f;
            postInvalidateDelayed(32);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
