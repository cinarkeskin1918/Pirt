package com.jarvis.ai;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_PERMS = 1002;

    private ArcReactorView reactorView;
    private TextView stateLabel;
    private TextView rootBadge, subTitleTv;
    private View thinkingView, starterWrap;
    private LinearLayout modeBar, devBar, terminalWrap;
    private View arcWrapView, chipScrollView;
    private final TextView[] modePills = new TextView[3];
    private TextView devWsTv, devStopBtn, terminalLogTv, termCwdTv;
    private ScrollView terminalScroll;
    private int activeMode = 0; // 0=Chat, 1=Dev Agent, 2=Terminal
    private String termCwd = "/storage/emulated/0/Download";
    private String currentSessionId = ChatSessionStore.createSessionId();
    private String pendingImageB64 = null;
    private LinearLayout attachPreviewBar;
    private TextView attachPreviewLabel;
    private static final int REQ_PICK_IMAGE = 201;
    private TextView cpuCard, ramCard, batCard;
    private LinearLayout chatContainer;
    private ScrollView logScroll;
    private EditText inputBox;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean rootAvailable = false;
    private SpeechRecognizer inAppRecognizer;
    private boolean inAppListening = false;

    private final BroadcastReceiver serviceReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String type = intent.getStringExtra(JarvisService.EXTRA_EVENT_TYPE);
            String text = intent.getStringExtra(JarvisService.EXTRA_TEXT);
            if ("WAKE".equals(type)) {
                reactorView.setState(ArcReactorView.State.LISTENING);
                reactorView.setActiveNode("VOICE");
                stateLabel.setText("LISTENING // WAKE DETECTED");
            } else if ("USER".equals(type) && text != null) {
                appendLog("YOU", text, "#38BDF8");
            } else if ("AGENT".equals(type) && text != null) {
                reactorView.setState(ArcReactorView.State.THINKING);
                reactorView.setActiveNode("VISION");
                appendLog("AGENT", text, "#A855F7");
            } else if ("JARVIS".equals(type) && text != null) {
                appendLog("J.A.R.V.I.S.", text, "#00F0FF");
                reactorView.setState(ArcReactorView.State.STANDBY);
                stateLabel.setText("SYSTEM ONLINE // TAP CORE TO SPEAK");
            }
        }
    };

    private final Runnable telemetryTicker = new Runnable() {
        @Override
        public void run() {
            updateTelemetry();
            handler.postDelayed(this, 3000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        RootShell.init(this);
        buildCyberpunkHud();
        requestNeededPermissions();

        new Thread(() -> {
            String priv = RootShell.getActivePrivilegeMode();
            rootAvailable = !RootShell.PRIV_NONE.equals(priv);
            if (rootAvailable) {
                RootShell.grantSystemPermissionsSelf(this);
            }
            runOnUiThread(() -> {
                applyPrivilegeBadge(priv);
                startJarvisService();
            });
        }).start();

        appendLog("J.A.R.V.I.S.", "All systems initialized and ready, " + JarvisPrefs.getCallName(this) + ".", "#00F0FF");
        addStarterCards();
        switchMainMode(0);
    }

    private void applyPrivilegeBadge(String priv) {
        if (rootBadge == null) return;
        if (RootShell.PRIV_ROOT.equals(priv)) {
            rootBadge.setText("● ROOT");
            rootBadge.setTextColor(Color.parseColor("#00E699"));
            rootBadge.setBackground(cyberBox("#081C18", "#00E699", 1, 14));
        } else if (RootShell.PRIV_ADB.equals(priv)) {
            rootBadge.setText("● IN-APP ADB");
            rootBadge.setTextColor(Color.parseColor("#00E5FF"));
            rootBadge.setBackground(cyberBox("#091B2E", "#00E5FF", 1, 14));
        } else {
            rootBadge.setText("● NO PRIV");
            rootBadge.setTextColor(Color.parseColor("#FF3366"));
            rootBadge.setBackground(cyberBox("#220A14", "#FF3366", 1, 14));
        }
    }

    private void buildCyberpunkHud() {
        JarvisUi.initFonts(this);
        JarvisSfx.init(this);
        android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
        stage.setBackgroundColor(JarvisUi.VOID);
        stage.addView(new CyberGridView(this), new android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);
        int pad = dp(16);
        root.setPadding(pad, dp(10), pad, pad);

        // Top Header Bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        android.widget.FrameLayout menuBtn = new android.widget.FrameLayout(this);
        menuBtn.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12), 12));
        menuBtn.setClickable(true);
        menuBtn.setFocusable(true);
        android.widget.ImageView menuIv = new android.widget.ImageView(this);
        menuIv.setImageResource(R.drawable.ic_menu);
        menuIv.setColorFilter(JarvisUi.TEXT_PRI);
        int mp0 = dp(9);
        menuIv.setPadding(mp0, mp0, mp0, mp0);
        menuBtn.addView(menuIv, new android.widget.FrameLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        mLp.rightMargin = dp(10);
        menuBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            showHistoryDrawer();
        });
        header.addView(menuBtn, mLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("PIRT");
        title.setTextColor(JarvisUi.TEXT_PRI);
        title.setTextSize(20f);
        title.setTypeface(JarvisUi.fontBold(this));
        title.setLetterSpacing(0.06f);
        titleCol.addView(title);

        subTitleTv = new TextView(this);
        subTitleTv.setText("KİŞİSEL ASİSTAN • İZMİR • " " + JarvisPrefs.getProviderLabel(JarvisPrefs.getAiProvider(this)) + " ▾");
        subTitleTv.setTextColor(JarvisUi.SKY);
        subTitleTv.setTextSize(10f);
        subTitleTv.setTypeface(JarvisUi.fontMono(this));
        subTitleTv.setLetterSpacing(0.08f);
        subTitleTv.setPadding(0, dp(2), dp(6), dp(2));
        subTitleTv.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            showQuickProviderSwitcher();
        });
        titleCol.addView(subTitleTv);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        rootBadge = new TextView(this);
        rootBadge.setText("● CHECKING");
        rootBadge.setTextColor(JarvisUi.AMBER);
        rootBadge.setTextSize(10.5f);
        rootBadge.setTypeface(JarvisUi.fontMono(this));
        rootBadge.setPadding(dp(11), dp(6), dp(11), dp(6));
        rootBadge.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE, JarvisUi.HAIRLINE, 16));
        header.addView(rootBadge);

        android.widget.FrameLayout settingsBtn = new android.widget.FrameLayout(this);
        settingsBtn.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 19), 19));
        settingsBtn.setClickable(true);
        settingsBtn.setFocusable(true);
        android.widget.ImageView gearIv = new android.widget.ImageView(this);
        gearIv.setImageResource(R.drawable.ic_settings);
        gearIv.setColorFilter(JarvisUi.TEXT_PRI);
        int gp = dp(9);
        gearIv.setPadding(gp, gp, gp, gp);
        settingsBtn.addView(gearIv, new android.widget.FrameLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout.LayoutParams cfgLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        cfgLp.leftMargin = dp(8);
        settingsBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            startActivity(new Intent(this, SettingsActivity.class));
        });
        header.addView(settingsBtn, cfgLp);

        root.addView(header);

        // Unified Glass Telemetry Pill (Replaces 3 boxy rectangles)
        LinearLayout telRow = new LinearLayout(this);
        telRow.setOrientation(LinearLayout.HORIZONTAL);
        telRow.setGravity(Gravity.CENTER_VERTICAL);
        telRow.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE, JarvisUi.HAIRLINE, 16));
        telRow.setPadding(dp(4), dp(8), dp(4), dp(8));
        LinearLayout.LayoutParams telLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        telLp.topMargin = dp(10);

        cpuCard = makeTelemetryCard("CPU\n-- MHz", "#00E5FF");
        ramCard = makeTelemetryCard("RAM\n-- / --", "#8B5CF6");
        batCard = makeTelemetryCard("POWER\n--%", "#00E699");

        telRow.addView(cpuCard, cardLp(0));
        telRow.addView(makeVertDivider());
        telRow.addView(ramCard, cardLp(0));
        telRow.addView(makeVertDivider());
        telRow.addView(batCard, cardLp(0));
        root.addView(telRow, telLp);

        // Arc Reactor with Ambient Radial Glow Backdrop
        android.widget.FrameLayout arcWrap = new android.widget.FrameLayout(this);
        View aura = new View(this);
        GradientDrawable auraBg = new GradientDrawable();
        auraBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        auraBg.setGradientRadius(dp(120));
        auraBg.setColors(new int[]{Color.parseColor("#2400E5FF"), Color.parseColor("#106366F1"), Color.TRANSPARENT});
        aura.setBackground(auraBg);
        arcWrap.addView(aura, new android.widget.FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        reactorView = new ArcReactorView(this);
        reactorView.setOnCoreClickListener(this::startVoiceInput);
        reactorView.setOnNodeClickListener(this::showNodeOverview);
        arcWrap.addView(reactorView, new android.widget.FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams arcLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(164));
        arcLp.topMargin = dp(4);
        arcWrapView = arcWrap;
        root.addView(arcWrap, arcLp);

        stateLabel = new TextView(this);
        stateLabel.setText("SYSTEM ONLINE • TAP CORE TO SPEAK");
        stateLabel.setTextColor(JarvisUi.TEXT_SEC);
        stateLabel.setTextSize(10.5f);
        stateLabel.setTypeface(JarvisUi.fontMono(this));
        stateLabel.setGravity(Gravity.CENTER);
        root.addView(stateLabel);

        // Quick Action Pills
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams chipScrollLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chipScrollLp.topMargin = dp(8);

        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        addChip(chipRow, "BRIEF", () -> {
            appendLog("YOU", "Daily Briefing", "#38BDF8");
            reactorView.setState(ArcReactorView.State.THINKING);
            reactorView.setActiveNode("TOOLS");
            stateLabel.setText("GENERATING BRIEFING...");
            new Thread(() -> {
                String brief = GeminiBrain.generateBriefing(this);
                runOnUiThread(() -> {
                    appendLog("J.A.R.V.I.S.", brief, "#00F0FF");
                    speakIfEnabled(brief);
                    reactorView.setState(ArcReactorView.State.STANDBY);
                    stateLabel.setText("SYSTEM ONLINE // TAP CORE TO SPEAK");
                });
            }).start();
        });
        addChip(chipRow, "NEWS", () -> submitCommand("Search latest top world and tech news today"));
        addChip(chipRow, "WEATHER", () -> submitCommand("What is the weather right now?"));
        addChip(chipRow, "MEM", () -> appendLog("MEMORY", JarvisMemory.getSummary(this), "#A855F7"));
        addChip(chipRow, "BOOST", () -> {
            appendLog("ROOT $", "am kill-all && drop_caches", "#00E699");
            new Thread(() -> {
                RootShell.exec("am kill-all && sync && echo 3 > /proc/sys/vm/drop_caches", 5000);
                runOnUiThread(() -> {
                    appendLog("J.A.R.V.I.S.", "Background memory optimized.", "#00F0FF");
                    speakIfEnabled("Background memory optimized.");
                });
            }).start();
        });
        addChip(chipRow, "SYS CHECK", () -> submitCommand("battery status"));
        addChip(chipRow, "WIFI ON", () -> submitCommand("wifi on"));
        addChip(chipRow, "WIFI OFF", () -> submitCommand("wifi off"));
        addChip(chipRow, "TORCH ON", () -> submitCommand("torch on"));
        addChip(chipRow, "TORCH OFF", () -> submitCommand("torch off"));
        addChip(chipRow, "CLEAR", () -> {
            chatContainer.removeAllViews();
            GeminiBrain.clearHistory();
            appendLog("J.A.R.V.I.S.", "Console cleared, " + JarvisPrefs.getCallName(this) + ".", "#00F0FF");
        });
        chipScroll.addView(chipRow);
        chipScrollView = chipScroll;
        root.addView(chipScroll, chipScrollLp);

        // Optional 3-Mode Segmented Switcher (Chat | Dev Agent | Terminal)
        modeBar = new LinearLayout(this);
        modeBar.setOrientation(LinearLayout.HORIZONTAL);
        modeBar.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE, JarvisUi.HAIRLINE, 14));
        modeBar.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mbLp.topMargin = dp(8);
        String[] modes = {"Chat", "Dev Agent", "Terminal"};
        for (int i = 0; i < 3; i++) {
            final int mIdx = i;
            TextView mp = new TextView(this);
            mp.setText(modes[i]);
            mp.setGravity(Gravity.CENTER);
            mp.setTextSize(11.5f);
            mp.setTypeface(JarvisUi.fontSemiBold(this));
            mp.setPadding(0, dp(7), 0, dp(7));
            mp.setOnClickListener(v -> {
                JarvisUi.haptic(v);
                switchMainMode(mIdx);
            });
            modePills[i] = mp;
            modeBar.addView(mp, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(modeBar, mbLp);

        // Dev Agent Workspace Bar (visible in Dev Agent mode)
        devBar = new LinearLayout(this);
        devBar.setOrientation(LinearLayout.HORIZONTAL);
        devBar.setGravity(Gravity.CENTER_VERTICAL);
        devBar.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12));
        devBar.setPadding(dp(12), dp(7), dp(8), dp(7));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dbLp.topMargin = dp(6);

        devWsTv = new TextView(this);
        devWsTv.setText("📁 " + JarvisPrefs.getDevWorkspace(this));
        devWsTv.setTextColor(JarvisUi.SKY);
        devWsTv.setTextSize(11f);
        devWsTv.setTypeface(JarvisUi.fontMono(this));
        devWsTv.setSingleLine(true);
        devWsTv.setOnClickListener(v -> showWorkspacePickerDialog());
        devBar.addView(devWsTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        devStopBtn = new TextView(this);
        devStopBtn.setText("STOP");
        devStopBtn.setTextColor(Color.WHITE);
        devStopBtn.setTextSize(10.5f);
        devStopBtn.setTypeface(JarvisUi.fontBold(this));
        devStopBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        devStopBtn.setBackground(JarvisUi.cardBg(this, JarvisUi.ROSE, JarvisUi.ROSE, 8));
        devStopBtn.setVisibility(View.GONE);
        devStopBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            CodingAgent.stop();
        });
        devBar.addView(devStopBtn);
        devBar.setVisibility(View.GONE);
        root.addView(devBar, dbLp);

        // Built-in Interactive Root/ADB Terminal (visible in Terminal mode)
        terminalWrap = new LinearLayout(this);
        terminalWrap.setOrientation(LinearLayout.VERTICAL);
        terminalWrap.setBackground(JarvisUi.cardBg(this, Color.parseColor("#060A14"), JarvisUi.HAIRLINE, 16));
        terminalWrap.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams twLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        twLp.topMargin = dp(8);

        termCwdTv = new TextView(this);
        termCwdTv.setText("root@android:" + termCwd + " $");
        termCwdTv.setTextColor(JarvisUi.EMERALD);
        termCwdTv.setTextSize(11f);
        termCwdTv.setTypeface(JarvisUi.fontMono(this));
        termCwdTv.setPadding(0, 0, 0, dp(6));
        terminalWrap.addView(termCwdTv);

        HorizontalScrollView tChipScroll = new HorizontalScrollView(this);
        tChipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tChipRow = new LinearLayout(this);
        tChipRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] tCmds = {"ls -la", "pwd", "id", "df -h", "ps -A | head -n 15", "git status"};
        for (String tc : tCmds) {
            addChip(tChipRow, tc, () -> runTerminalCommand(tc));
        }
        addChip(tChipRow, "Clear", () -> {
            if (terminalLogTv != null) terminalLogTv.setText("");
        });
        tChipScroll.addView(tChipRow);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tcLp.bottomMargin = dp(8);
        terminalWrap.addView(tChipScroll, tcLp);

        terminalScroll = new ScrollView(this);
        terminalLogTv = new TextView(this);
        terminalLogTv.setTextColor(Color.parseColor("#CBD5E1"));
        terminalLogTv.setTextSize(11.5f);
        terminalLogTv.setTypeface(JarvisUi.fontMono(this));
        terminalLogTv.setLineSpacing(2f, 1.15f);
        terminalLogTv.setTextIsSelectable(true);
        terminalLogTv.setText("J.A.R.V.I.S. Root/ADB Terminal ready.\n");
        terminalScroll.addView(terminalLogTv);
        terminalWrap.addView(terminalScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        terminalWrap.setVisibility(View.GONE);
        root.addView(terminalWrap, twLp);

        // Borderless Elevated Chat Feed
        logScroll = new ScrollView(this);
        logScroll.setPadding(dp(2), dp(6), dp(2), dp(6));
        logScroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        logLp.topMargin = dp(8);

        chatContainer = new LinearLayout(this);
        chatContainer.setOrientation(LinearLayout.VERTICAL);
        chatContainer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b != ob) {
                logScroll.post(() -> logScroll.smoothScrollTo(0, b));
            }
        });
        logScroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if ((b - t) != (ob - ot)) {
                logScroll.postDelayed(() -> logScroll.smoothScrollTo(0, chatContainer.getBottom()), 50);
            }
        });
        logScroll.addView(chatContainer, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(logScroll, logLp);

        // Attachment preview pill (hidden unless an image/screenshot is attached)
        attachPreviewBar = new LinearLayout(this);
        attachPreviewBar.setOrientation(LinearLayout.HORIZONTAL);
        attachPreviewBar.setGravity(Gravity.CENTER_VERTICAL);
        attachPreviewBar.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ACTIVE, JarvisUi.SKY, 12));
        attachPreviewBar.setPadding(dp(12), dp(6), dp(10), dp(6));
        attachPreviewBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams apLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        apLp.topMargin = dp(6);

        attachPreviewLabel = new TextView(this);
        attachPreviewLabel.setText("Image attached");
        attachPreviewLabel.setTextColor(JarvisUi.CYAN);
        attachPreviewLabel.setTextSize(11.5f);
        attachPreviewLabel.setTypeface(JarvisUi.fontSemiBold(this));
        attachPreviewBar.addView(attachPreviewLabel);

        TextView rmAttach = new TextView(this);
        rmAttach.setText("  ✕");
        rmAttach.setTextColor(JarvisUi.ROSE);
        rmAttach.setTextSize(12f);
        rmAttach.setTypeface(JarvisUi.fontBold(this));
        rmAttach.setOnClickListener(v -> clearAttachment());
        attachPreviewBar.addView(rmAttach);
        root.addView(attachPreviewBar, apLp);

        // Floating Glass Pill Composer
        LinearLayout inputBar = new LinearLayout(this);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE, Color.parseColor("#22304C"), 28));
        inputBar.setPadding(dp(8), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = dp(8);

        android.widget.FrameLayout attachBtn = new android.widget.FrameLayout(this);
        attachBtn.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 18), 18));
        attachBtn.setClickable(true);
        attachBtn.setFocusable(true);
        android.widget.ImageView attIv = new android.widget.ImageView(this);
        attIv.setImageResource(R.drawable.ic_plus);
        attIv.setColorFilter(JarvisUi.SKY);
        int ap0 = dp(8);
        attIv.setPadding(ap0, ap0, ap0, ap0);
        attachBtn.addView(attIv, new android.widget.FrameLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout.LayoutParams atLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        atLp.rightMargin = dp(8);
        attachBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            showAttachPickerDialog();
        });
        inputBar.addView(attachBtn, atLp);

        inputBox = new EditText(this);
        inputBox.setHint("Message J.A.R.V.I.S...");
        inputBox.setHintTextColor(JarvisUi.TEXT_MUTED);
        inputBox.setTextColor(JarvisUi.TEXT_PRI);
        inputBox.setTextSize(14f);
        inputBox.setTypeface(JarvisUi.fontMedium(this));
        inputBox.setBackground(null);
        inputBox.setPadding(0, dp(8), dp(8), dp(8));
        inputBox.setImeOptions(EditorInfo.IME_ACTION_SEND);
        inputBox.setSingleLine(true);
        inputBox.setOnEditorActionListener((v, actionId, event) -> {
            sendFromInput();
            return true;
        });
        inputBox.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                logScroll.postDelayed(() -> logScroll.smoothScrollTo(0, chatContainer.getBottom()), 250);
            }
        });
        inputBar.addView(inputBox, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        android.widget.FrameLayout micBtn = new android.widget.FrameLayout(this);
        micBtn.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 20), 20));
        micBtn.setClickable(true);
        micBtn.setFocusable(true);
        android.widget.ImageView micIv = new android.widget.ImageView(this);
        micIv.setImageResource(R.drawable.ic_mic);
        micIv.setColorFilter(JarvisUi.TEXT_PRI);
        int mp = dp(10);
        micIv.setPadding(mp, mp, mp, mp);
        micBtn.addView(micIv, new android.widget.FrameLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout.LayoutParams micLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        micLp.rightMargin = dp(6);
        micBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            startVoiceInput();
        });
        inputBar.addView(micBtn, micLp);

        android.widget.FrameLayout sendBtn = new android.widget.FrameLayout(this);
        GradientDrawable sendGd = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[]{JarvisUi.CYAN, JarvisUi.SKY}
        );
        sendGd.setCornerRadius(dp(20));
        sendBtn.setBackground(JarvisUi.ripple(this, sendGd, 20));
        sendBtn.setClickable(true);
        sendBtn.setFocusable(true);
        android.widget.ImageView sendIv = new android.widget.ImageView(this);
        sendIv.setImageResource(R.drawable.ic_send);
        sendIv.setColorFilter(JarvisUi.VOID);
        sendIv.setPadding(mp, mp, mp, mp);
        sendBtn.addView(sendIv, new android.widget.FrameLayout.LayoutParams(dp(40), dp(40)));
        sendBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            sendFromInput();
        });
        inputBar.addView(sendBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        root.addView(inputBar, barLp);
        stage.addView(root, new android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        stage.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets sys = insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime());
            root.setPadding(pad + sys.left, dp(10) + sys.top, pad + sys.right, pad + sys.bottom);
            return insets;
        });
        setContentView(stage);
    }

    private View makeVertDivider() {
        View v = new View(this);
        v.setBackgroundColor(JarvisUi.HAIRLINE);
        return new View(this) {{
            setBackgroundColor(JarvisUi.HAIRLINE);
            setLayoutParams(new LinearLayout.LayoutParams(dp(1), dp(26)));
        }};
    }

    private TextView makeTelemetryCard(String text, String accentHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(JarvisUi.TEXT_PRI);
        tv.setTextSize(11f);
        tv.setTypeface(JarvisUi.fontMono(this));
        tv.setGravity(Gravity.CENTER);
        tv.setLineSpacing(2f, 1.15f);
        tv.setPadding(dp(6), dp(2), dp(6), dp(2));
        return tv;
    }

    private LinearLayout.LayoutParams cardLp(int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = leftMargin;
        return lp;
    }

    private void addChip(LinearLayout parent, String label, Runnable action) {
        LinearLayout chip = JarvisUi.actionButton(this, 0, label, JarvisUi.BTN_TONAL, v -> action.run());
        chip.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(33));
        lp.rightMargin = dp(8);
        parent.addView(chip, lp);
    }

    private GradientDrawable cyberBox(String fillHex, String strokeHex, int strokeDp, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setStroke(dp(strokeDp), Color.parseColor(strokeHex));
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void sendFromInput() {
        String txt = inputBox.getText().toString().trim();
        if (txt.isEmpty()) return;
        inputBox.setText("");
        submitCommand(txt);
    }

    private void submitCommand(String text) {
        if (activeMode == 2) {
            runTerminalCommand(text);
            return;
        }
        if (activeMode == 1) {
            runDevAgentTask(text);
            return;
        }
        removeStarterCards();
        JarvisSfx.playSend(this);
        final String attachedImg = pendingImageB64;
        clearAttachment();
        appendLog("YOU", (attachedImg != null ? "[Image Attached] " : "") + text, "#38BDF8");
        showThinkingBubble();
        reactorView.setState(ArcReactorView.State.THINKING);
        reactorView.setActiveNode("NEURAL");
        stateLabel.setText("PROCESSING • NEURAL CORE");

        new Thread(() -> {
            String offline = attachedImg == null ? RootShell.tryOfflineCommand(this, text) : null;
            if (offline != null) {
                runOnUiThread(() -> {
                    removeThinkingBubble();
                    JarvisSfx.playDone(this);
                    appendLog("J.A.R.V.I.S.", offline, "#00F0FF");
                    speakIfEnabled(offline);
                    reactorView.setState(ArcReactorView.State.STANDBY);
                    stateLabel.setText("SYSTEM ONLINE • TAP CORE TO SPEAK");
                });
                return;
            }

            GeminiBrain.BrainResponse resp = GeminiBrain.ask(this, text, attachedImg);
            if (resp.isAgentMode) {
                String goal = (resp.agentGoal != null && !resp.agentGoal.isEmpty()) ? resp.agentGoal : text;
                runOnUiThread(() -> {
                    removeThinkingBubble();
                    appendLog("J.A.R.V.I.S.", resp.reply, "#00F0FF");
                    speakIfEnabled(resp.reply);
                    Intent ag = new Intent(this, JarvisService.class);
                    ag.setAction(JarvisService.ACTION_RUN_AGENT);
                    ag.putExtra(JarvisService.EXTRA_TEXT, goal);
                    startService(ag);
                });
                return;
            }
            boolean hasDanger = false;
            for (String c : resp.commands) {
                if (RootShell.isDangerousCommand(c)) hasDanger = true;
            }

            if ((resp.requiresConfirm || hasDanger) && !resp.commands.isEmpty() && JarvisPrefs.isSafetyShieldEnabled(this)) {
                runOnUiThread(() -> {
                    removeThinkingBubble();
                    showDangerDialog(resp);
                });
            } else {
                executeCommandsAndFinish(resp);
            }
        }).start();
    }

    private void executeCommandsAndFinish(GeminiBrain.BrainResponse resp) {
        StringBuilder cmdOut = new StringBuilder();
        for (String c : resp.commands) {
            runOnUiThread(() -> {
                removeThinkingBubble();
                reactorView.setActiveNode("ROOT");
                appendLog("ROOT $", c, "#00E699");
            });
            RootShell.ExecResult res = RootShell.exec(c, 10000);
            String out = res.combined();
            if (!out.isEmpty()) cmdOut.append(out).append("\n");
        }
        runOnUiThread(() -> {
            removeThinkingBubble();
            appendLog("J.A.R.V.I.S.", resp.reply, "#00F0FF");
            if (cmdOut.length() > 0) {
                appendLog("OUTPUT", cmdOut.toString().trim(), "#94A3B8");
            }
            speakIfEnabled(resp.reply);
            reactorView.setState(ArcReactorView.State.STANDBY);
            stateLabel.setText("SYSTEM ONLINE // TAP CORE TO SPEAK");
        });
    }

    private void showNodeOverview(String nodeId) {
        String subtitle;
        int iconRes;
        final List<String[]> rows = new ArrayList<>();
        String actionLabel = null;
        Runnable action = null;

        switch (nodeId) {
            case "NEURAL": {
                String prov = JarvisPrefs.getAiProvider(this);
                iconRes = R.drawable.ic_sparkles;
                subtitle = "Multi-Provider Intelligence Core";
                rows.add(new String[]{"Provider", JarvisPrefs.getProviderLabel(prov)});
                rows.add(new String[]{"Model", JarvisPrefs.getProviderModel(this, prov)});
                rows.add(new String[]{"API Key", JarvisPrefs.AI_FREE.equals(prov) ? "Not Required (Free)" : (JarvisPrefs.getProviderApiKey(this, prov).isEmpty() ? "Missing" : "Configured")});
                rows.add(new String[]{"Auto-Fallback", JarvisPrefs.isAutoFallbackFree(this) ? "Enabled (Free AI)" : "Disabled"});
                actionLabel = "Reset Context";
                action = () -> {
                    GeminiBrain.clearHistory();
                    appendLog("NEURAL", "Conversation context reset.", "#00F0FF");
                };
                break;
            }
            case "ROOT": {
                RootShell.Telemetry t = RootShell.getTelemetry(this);
                String priv = RootShell.getActivePrivilegeMode();
                iconRes = R.drawable.ic_terminal;
                subtitle = "Privilege & Hardware Telemetry";
                rows.add(new String[]{"Privilege", RootShell.PRIV_ROOT.equals(priv) ? "Root (uid=0)" : (RootShell.PRIV_ADB.equals(priv) ? "In-App ADB (uid=2000)" : "Limited")});
                rows.add(new String[]{"CPU Clock", t.cpuFreqMhz + " MHz"});
                rows.add(new String[]{"Memory", t.ramUsedMb + " / " + t.ramTotalMb + " MB"});
                rows.add(new String[]{"Power", t.batteryPct + "% • " + String.format(Locale.US, "%.1f°C", t.batteryTempC)});
                actionLabel = "System Check";
                action = () -> submitCommand("battery status");
                break;
            }
            case "VISION": {
                iconRes = R.drawable.ic_zap;
                subtitle = "AndroDive Autonomous Screen Engine";
                rows.add(new String[]{"Mode", JarvisPrefs.isAndroDiveVisionEnabled(this) ? "Hybrid Vision + UI Tree" : "UI Tree Only"});
                rows.add(new String[]{"Safety Gate", JarvisPrefs.isAndroDiveConfirmGate(this) ? "Armed (Confirm?)" : "Disabled"});
                rows.add(new String[]{"MCP Server", JarvisPrefs.isAndroDiveMcpEnabled(this) ? "127.0.0.1:8765" : "Standby"});
                actionLabel = "Scan Screen";
                action = () -> submitCommand("Summarize what is currently on my screen");
                break;
            }
            case "MEMORY": {
                iconRes = R.drawable.ic_shield;
                subtitle = "Persistent Long-Term Memory";
                rows.add(new String[]{"Stored Facts", JarvisMemory.getSummary(this)});
                break;
            }
            case "TOOLS": {
                iconRes = R.drawable.ic_orb;
                subtitle = "Integrated Real-Time Subsystems";
                rows.add(new String[]{"Web Search", "Live Grounded Search"});
                rows.add(new String[]{"Weather", "Real-Time Forecast"});
                rows.add(new String[]{"Scheduler", "Alarm Reminders"});
                rows.add(new String[]{"Briefing", "Telemetry + Weather"});
                actionLabel = "Run Briefing";
                action = () -> {
                    appendLog("YOU", "Daily Briefing", "#38BDF8");
                    new Thread(() -> {
                        String brief = GeminiBrain.generateBriefing(this);
                        runOnUiThread(() -> {
                            appendLog("J.A.R.V.I.S.", brief, "#00F0FF");
                            speakIfEnabled(brief);
                        });
                    }).start();
                };
                break;
            }
            case "VOICE": {
                iconRes = R.drawable.ic_volume;
                subtitle = "Bilingual Synthesis & Wake Engine";
                rows.add(new String[]{"TTS Engine", JarvisPrefs.getVoiceEngine(this)});
                rows.add(new String[]{"Wake Mode", JarvisPrefs.getWakeMode(this)});
                rows.add(new String[]{"Language", JarvisPrefs.getVoiceLang(this)});
                actionLabel = "Open Settings";
                action = () -> startActivity(new Intent(this, SettingsActivity.class));
                break;
            }
            default: {
                iconRes = R.drawable.ic_sparkles;
                subtitle = "Core Subsystem";
                rows.add(new String[]{"Status", "Online & Operational"});
                break;
            }
        }

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 16));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(5), 0, dp(5));

            TextView kTv = new TextView(this);
            kTv.setText(r[0]);
            kTv.setTextColor(JarvisUi.TEXT_SEC);
            kTv.setTextSize(12f);
            kTv.setTypeface(JarvisUi.fontMedium(this));
            row.addView(kTv, new LinearLayout.LayoutParams(dp(105), LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView vTv = new TextView(this);
            vTv.setText(r[1]);
            vTv.setTextColor(JarvisUi.TEXT_PRI);
            vTv.setTextSize(12.5f);
            vTv.setTypeface(JarvisUi.fontSemiBold(this));
            row.addView(vTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(row);

            if (i < rows.size() - 1) {
                View sep = new View(this);
                sep.setBackgroundColor(JarvisUi.HAIRLINE);
                card.addView(sep, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
            }
        }
        content.addView(card);

        final Runnable finalAct = action;
        final Dialog[] holder = new Dialog[1];
        holder[0] = JarvisUi.showModal(
            this,
            nodeId + " Subsystem",
            subtitle,
            content,
            actionLabel,
            v -> {
                if (holder[0] != null) holder[0].dismiss();
                if (finalAct != null) finalAct.run();
            },
            "Close"
        );
    }

    private void showDangerDialog(GeminiBrain.BrainResponse resp) {
        reactorView.setState(ArcReactorView.State.ALERT);
        stateLabel.setText("SAFETY SHIELD • CONFIRMATION REQUIRED");

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView msgTv = new TextView(this);
        msgTv.setText(resp.reply);
        msgTv.setTextColor(JarvisUi.TEXT_PRI);
        msgTv.setTextSize(13f);
        msgTv.setTypeface(JarvisUi.fontMedium(this));
        msgTv.setPadding(0, 0, 0, dp(10));
        content.addView(msgTv);

        StringBuilder sb = new StringBuilder();
        for (String c : resp.commands) sb.append("$ ").append(c).append("\n");
        TextView cmdTv = new TextView(this);
        cmdTv.setText(sb.toString().trim());
        cmdTv.setTextColor(JarvisUi.AMBER);
        cmdTv.setTextSize(11.5f);
        cmdTv.setTypeface(JarvisUi.fontMono(this));
        cmdTv.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, Color.parseColor("#4C2B10"), 12));
        cmdTv.setPadding(dp(12), dp(10), dp(12), dp(10));
        content.addView(cmdTv);

        final Dialog[] holder = new Dialog[1];
        holder[0] = JarvisUi.showModal(
            this,
            "Root Safety Shield",
            "Review command before execution",
            content,
            "Execute",
            v -> {
                if (holder[0] != null) holder[0].dismiss();
                new Thread(() -> executeCommandsAndFinish(resp)).start();
            },
            "Abort"
        );
        holder[0].setOnDismissListener(d -> {
            if (reactorView.getVisibility() == View.VISIBLE) {
                reactorView.setState(ArcReactorView.State.STANDBY);
                stateLabel.setText("SYSTEM ONLINE • TAP CORE TO SPEAK");
            }
        });
    }

    private void speakIfEnabled(String text) {
        if (!JarvisPrefs.isVoiceReplyEnabled(this)) return;
        Intent i = new Intent(this, JarvisService.class);
        i.setAction(JarvisService.ACTION_SPEAK);
        i.putExtra(JarvisService.EXTRA_TEXT, text);
        startService(i);
    }

    private void startVoiceInput() {
        if (GeminiTts.isSpeaking()) {
            GeminiTts.stop();
            reactorView.setState(ArcReactorView.State.STANDBY);
            stateLabel.setText("SPEECH INTERRUPTED // TAP CORE TO SPEAK");
            return;
        }
        if (inAppListening) {
            stopInAppListening();
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            appendLog("ERROR", "Speech recognizer unavailable on device.", "#FF3366");
            return;
        }
        stopInAppListening();
        JarvisSfx.playWake(this);
        inAppListening = true;
        reactorView.setState(ArcReactorView.State.LISTENING);
        reactorView.setActiveNode("VOICE");
        stateLabel.setText("LISTENING // SPEAK NOW");

        try {
            inAppRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            inAppRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() { reactorView.setAudioLevel(0f); }
                @Override public void onEvent(int eventType, Bundle params) {}

                @Override
                public void onRmsChanged(float rmsdB) {
                    float norm = Math.max(0f, Math.min(1f, (rmsdB + 2f) / 10f));
                    reactorView.setAudioLevel(norm);
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> part = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (part != null && !part.isEmpty()) {
                        stateLabel.setText("HEARING: " + part.get(0));
                    }
                }

                @Override
                public void onError(int error) {
                    stopInAppListening();
                    stateLabel.setText("SYSTEM ONLINE // TAP CORE TO SPEAK");
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> res = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    stopInAppListening();
                    if (res != null && !res.isEmpty()) {
                        submitCommand(res.get(0));
                    } else {
                        stateLabel.setText("SYSTEM ONLINE // TAP CORE TO SPEAK");
                    }
                }
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            String lang = JarvisPrefs.getVoiceLang(this);
            if (!"auto".equals(lang)) {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            }
            inAppRecognizer.startListening(intent);
        } catch (Throwable t) {
            stopInAppListening();
            appendLog("ERROR", "Mic error: " + t.getMessage(), "#FF3366");
        }
    }

    private void stopInAppListening() {
        inAppListening = false;
        if (inAppRecognizer != null) {
            try { inAppRecognizer.destroy(); } catch (Throwable ignored) {}
            inAppRecognizer = null;
        }
        reactorView.setAudioLevel(0f);
        if (reactorView.getState() == ArcReactorView.State.LISTENING) {
            reactorView.setState(ArcReactorView.State.STANDBY);
        }
    }

    private void appendLog(String tag, String msg, String hexColor) {
        appendLog(tag, msg, hexColor, true);
    }

    private void appendLog(String tag, String msg, String hexColor, boolean persist) {
        if (persist && !"All systems initialized and ready".regionMatches(0, msg, 0, Math.min(28, msg.length()))) {
            ChatSessionStore.appendMessage(this, currentSessionId, tag, msg, hexColor);
        }
        String time = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        boolean isUser = "YOU".equals(tag);
        boolean isCode = "ROOT $".equals(tag) || "OUTPUT".equals(tag);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(isUser ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(8);

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));

        if (isUser) {
            GradientDrawable userGd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#123052"), Color.parseColor("#0E233D")}
            );
            userGd.setCornerRadius(dp(18));
            bubble.setBackground(userGd);
        } else if (isCode) {
            bubble.setBackground(JarvisUi.cardBg(this, Color.parseColor("#081218"), Color.parseColor("#11332B"), 14));
        } else if ("AGENT".equals(tag)) {
            bubble.setBackground(JarvisUi.cardBg(this, Color.parseColor("#161129"), Color.parseColor("#352463"), 16));
        } else {
            bubble.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE, JarvisUi.HAIRLINE, 18));
        }

        TextView head = new TextView(this);
        head.setText(tag + " • " + time);
        head.setTextColor(Color.parseColor(hexColor));
        head.setTextSize(10f);
        head.setTypeface(JarvisUi.fontMono(this));
        bubble.addView(head);

        if ("J.A.R.V.I.S.".equals(tag) && (msg.contains("```") || msg.contains("**") || msg.contains("##") || msg.contains("\n- "))) {
            MarkdownRenderer.render(this, bubble, msg, cmd -> {
                switchMainMode(2);
                runTerminalCommand(cmd);
            });
        } else {
            TextView body = new TextView(this);
            body.setText(msg);
            body.setTextColor(isCode ? Color.parseColor("#A7F3D0") : JarvisUi.TEXT_PRI);
            body.setTextSize(isCode ? 11.5f : 13.5f);
            body.setTypeface(isCode ? JarvisUi.fontMono(this) : JarvisUi.fontMedium(this));
            body.setLineSpacing(3f, 1.18f);
            body.setTextIsSelectable(true);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            bLp.topMargin = dp(3);
            bubble.addView(body, bLp);
        }

        LinearLayout.LayoutParams bubLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (isUser) bubLp.leftMargin = dp(42);
        else bubLp.rightMargin = dp(24);
        row.addView(bubble, bubLp);

        if ("J.A.R.V.I.S.".equals(tag) && !msg.startsWith("All systems initialized")) {
            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            actRow.setPadding(dp(4), dp(4), 0, 0);

            TextView copyPill = new TextView(this);
            copyPill.setText("Copy");
            copyPill.setTextColor(JarvisUi.TEXT_SEC);
            copyPill.setTextSize(10.5f);
            copyPill.setTypeface(JarvisUi.fontSemiBold(this));
            copyPill.setPadding(dp(10), dp(4), dp(10), dp(4));
            copyPill.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 10), 10));
            copyPill.setOnClickListener(v -> {
                JarvisUi.haptic(v);
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("JARVIS", msg));
                    Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
                }
            });
            LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cpLp.rightMargin = dp(6);
            actRow.addView(copyPill, cpLp);

            TextView spkPill = new TextView(this);
            spkPill.setText("Speak ▶");
            spkPill.setTextColor(JarvisUi.SKY);
            spkPill.setTextSize(10.5f);
            spkPill.setTypeface(JarvisUi.fontSemiBold(this));
            spkPill.setPadding(dp(10), dp(4), dp(10), dp(4));
            spkPill.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 10), 10));
            spkPill.setOnClickListener(v -> {
                JarvisUi.haptic(v);
                Intent si = new Intent(this, JarvisService.class);
                si.setAction(JarvisService.ACTION_SPEAK);
                si.putExtra(JarvisService.EXTRA_TEXT, msg);
                startForegroundService(si);
            });
            actRow.addView(spkPill);
            row.addView(actRow);
        }

        if (chatContainer.getChildCount() > 80) {
            chatContainer.removeViewAt(0);
        }
        JarvisUi.animateFadeIn(row);
        chatContainer.addView(row, rowLp);
        logScroll.postDelayed(() -> logScroll.smoothScrollTo(0, chatContainer.getBottom()), 40);
    }

    private void updateTelemetry() {
        new Thread(() -> {
            RootShell.Telemetry t = RootShell.getTelemetry(this);
            runOnUiThread(() -> {
                cpuCard.setText("CPU\n" + t.cpuFreqMhz + " MHz");
                ramCard.setText("RAM\n" + t.ramUsedMb + "/" + t.ramTotalMb + "M");
                batCard.setText("POWER\n" + t.batteryPct + "% • " + String.format(Locale.US, "%.0f°C", t.batteryTempC));
            });
        }).start();
    }

    private void requestNeededPermissions() {
        List<String> perms = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!perms.isEmpty()) {
            requestPermissions(perms.toArray(new String[0]), REQ_PERMS);
        }
    }

    private void startJarvisService() {
        Intent i = new Intent(this, JarvisService.class);
        i.setAction(JarvisService.ACTION_UPDATE);
        startForegroundService(i);
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(JarvisService.ACTION_EVENT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(serviceReceiver, f, RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(serviceReceiver, f);
        }
        handler.post(telemetryTicker);
        if (subTitleTv != null) {
            subTitleTv.setText("NEURAL CORE • " + JarvisPrefs.getProviderLabel(JarvisPrefs.getAiProvider(this)) + " ▾");
        }
        boolean devOn = JarvisPrefs.isDevAgentEnabled(this);
        if (modeBar != null) modeBar.setVisibility(devOn ? View.VISIBLE : View.GONE);
        if (!devOn && activeMode != 0) switchMainMode(0);
        if (devWsTv != null) devWsTv.setText("📁 " + JarvisPrefs.getDevWorkspace(this));
        new Thread(() -> {
            String priv = RootShell.getActivePrivilegeMode();
            rootAvailable = !RootShell.PRIV_NONE.equals(priv);
            runOnUiThread(() -> applyPrivilegeBadge(priv));
        }).start();
    }

    private void switchMainMode(int mode) {
        activeMode = mode;
        for (int i = 0; i < 3; i++) {
            boolean act = (i == mode);
            if (modePills[i] != null) {
                modePills[i].setBackground(act ? JarvisUi.cardBg(this, JarvisUi.CYAN, JarvisUi.CYAN, 11) : null);
                modePills[i].setTextColor(act ? JarvisUi.VOID : JarvisUi.TEXT_SEC);
            }
        }
        boolean isTerm = (mode == 2);
        boolean isDev = (mode == 1);
        if (arcWrapView != null) arcWrapView.setVisibility(isTerm ? View.GONE : View.VISIBLE);
        if (stateLabel != null) stateLabel.setVisibility(isTerm ? View.GONE : View.VISIBLE);
        if (chipScrollView != null) chipScrollView.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        if (devBar != null) devBar.setVisibility(isDev ? View.VISIBLE : View.GONE);
        if (logScroll != null) logScroll.setVisibility(isTerm ? View.GONE : View.VISIBLE);
        if (terminalWrap != null) terminalWrap.setVisibility(isTerm ? View.VISIBLE : View.GONE);
        if (inputBox != null) {
            if (isTerm) inputBox.setHint("$ Enter root / ADB shell command...");
            else if (isDev) inputBox.setHint("Give Dev Agent a coding or root task...");
            else inputBox.setHint("Message J.A.R.V.I.S...");
        }
    }

    private void showWorkspacePickerDialog() {
        android.widget.EditText et = new android.widget.EditText(this);
        et.setText(JarvisPrefs.getDevWorkspace(this));
        et.setTextColor(JarvisUi.TEXT_PRI);
        et.setTextSize(13f);
        et.setTypeface(JarvisUi.fontMono(this));
        et.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));

        final Dialog[] holder = new Dialog[1];
        holder[0] = JarvisUi.showModal(this, "Dev Workspace Path", "Active directory for Dev Agent & Terminal", et, "Set Path", v -> {
            String p = et.getText().toString().trim();
            if (!p.isEmpty()) {
                JarvisPrefs.setDevWorkspace(this, p);
                termCwd = p;
                if (devWsTv != null) devWsTv.setText("📁 " + p);
                if (termCwdTv != null) termCwdTv.setText("root@android:" + termCwd + " $");
            }
            if (holder[0] != null) holder[0].dismiss();
        }, "Cancel");
    }

    private void runTerminalCommand(String cmd) {
        if (terminalLogTv == null) return;
        String trimmed = cmd.trim();
        terminalLogTv.append("\n$ " + trimmed + "\n");
        if (trimmed.startsWith("cd ")) {
            String target = trimmed.substring(3).trim();
            String next = target.startsWith("/") ? target : (termCwd.endsWith("/") ? termCwd + target : termCwd + "/" + target);
            new Thread(() -> {
                RootShell.ExecResult r = RootShell.exec("cd \"" + next.replace("\"", "\\\"") + "\" && pwd", 4000);
                runOnUiThread(() -> {
                    if (r.exitCode == 0 && r.stdout != null && !r.stdout.trim().isEmpty()) {
                        termCwd = r.stdout.trim();
                        termCwdTv.setText("root@android:" + termCwd + " $");
                    } else {
                        terminalLogTv.append(r.combined() + "\n");
                    }
                    terminalScroll.post(() -> terminalScroll.fullScroll(View.FOCUS_DOWN));
                });
            }).start();
            return;
        }
        new Thread(() -> {
            RootShell.ExecResult r = RootShell.exec("cd \"" + termCwd.replace("\"", "\\\"") + "\" && " + trimmed, 15000);
            String out = r.combined();
            runOnUiThread(() -> {
                if (!out.isEmpty()) terminalLogTv.append(out + "\n");
                else terminalLogTv.append("(exit " + r.exitCode + ")\n");
                terminalScroll.post(() -> terminalScroll.fullScroll(View.FOCUS_DOWN));
            });
        }).start();
    }

    private void runDevAgentTask(String goal) {
        removeStarterCards();
        appendLog("YOU", goal, "#38BDF8");
        showThinkingBubble();
        if (devStopBtn != null) devStopBtn.setVisibility(View.VISIBLE);
        reactorView.setState(ArcReactorView.State.THINKING);
        reactorView.setActiveNode("TOOLS");
        stateLabel.setText("DEV AGENT • WORKING");

        CodingAgent.runTask(this, goal, new CodingAgent.Callback() {
            @Override
            public void onToolStep(int step, String tool, String summary, String output, boolean ok) {
                runOnUiThread(() -> {
                    removeThinkingBubble();
                    appendToolCard(step, tool, summary, output, ok);
                    showThinkingBubble();
                });
            }

            @Override
            public void onConfirmRequired(String tool, String detail, java.util.concurrent.atomic.AtomicBoolean approved, java.util.concurrent.CountDownLatch latch) {
                runOnUiThread(() -> {
                    TextView tv = new TextView(MainActivity.this);
                    tv.setText(detail);
                    tv.setTextColor(JarvisUi.AMBER);
                    tv.setTextSize(12f);
                    tv.setTypeface(JarvisUi.fontMono(MainActivity.this));
                    tv.setBackground(JarvisUi.cardBg(MainActivity.this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12));
                    tv.setPadding(dp(12), dp(10), dp(12), dp(10));

                    final Dialog[] holder = new Dialog[1];
                    holder[0] = JarvisUi.showModal(MainActivity.this, "Approve " + tool + "?", "Dev Agent requests permission", tv, "Approve", v -> {
                        approved.set(true);
                        if (holder[0] != null) holder[0].dismiss();
                        latch.countDown();
                    }, "Deny");
                    holder[0].setOnDismissListener(d -> {
                        if (latch.getCount() > 0) latch.countDown();
                    });
                });
            }

            @Override
            public void onFinished(String reply, String modelUsed) {
                runOnUiThread(() -> {
                    removeThinkingBubble();
                    if (devStopBtn != null) devStopBtn.setVisibility(View.GONE);
                    appendLog("J.A.R.V.I.S.", reply + "\n\n[Model: " + modelUsed + "]", "#00F0FF");
                    speakIfEnabled(reply);
                    reactorView.setState(ArcReactorView.State.STANDBY);
                    stateLabel.setText("SYSTEM ONLINE • TAP CORE TO SPEAK");
                });
            }
        });
    }

    private void appendToolCard(int step, String tool, String summary, String output, boolean ok) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(JarvisUi.cardBg(this, Color.parseColor("#0A111F"), ok ? Color.parseColor("#163832") : Color.parseColor("#3D1A24"), 14));
        card.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);

        TextView hdr = new TextView(this);
        hdr.setText((ok ? "✓ " : "✕ ") + "Step " + step + " • " + tool + " — " + summary);
        hdr.setTextColor(ok ? JarvisUi.EMERALD : JarvisUi.ROSE);
        hdr.setTextSize(11.5f);
        hdr.setTypeface(JarvisUi.fontSemiBold(this));
        card.addView(hdr);

        if (output != null && !output.trim().isEmpty()) {
            String snippet = output.trim();
            if (snippet.length() > 360) snippet = snippet.substring(0, 360) + "...";
            TextView outTv = new TextView(this);
            outTv.setText(snippet);
            outTv.setTextColor(JarvisUi.TEXT_SEC);
            outTv.setTextSize(10.5f);
            outTv.setTypeface(JarvisUi.fontMono(this));
            outTv.setPadding(0, dp(4), 0, 0);
            card.addView(outTv);
        }
        chatContainer.addView(card, lp);
        JarvisUi.animateFadeIn(card);
    }

    private void addStarterCards() {
        removeStarterCards();
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(6), 0, dp(4));

        TextView hdr = new TextView(this);
        hdr.setText("SUGGESTED ACTIONS");
        hdr.setTextColor(JarvisUi.TEXT_MUTED);
        hdr.setTextSize(10.5f);
        hdr.setTypeface(JarvisUi.fontMono(this));
        hdr.setLetterSpacing(0.08f);
        hdr.setPadding(dp(4), dp(2), 0, dp(8));
        wrap.addView(hdr);

        addStarterRow(wrap, R.drawable.ic_sparkles, "Daily System Briefing", "CPU, RAM, battery health & live local weather", () -> submitCommand("Give me a quick system and weather briefing"));
        addStarterRow(wrap, R.drawable.ic_zap, "AndroDive Screen Automation", "Open YouTube and search for Iron Man JARVIS", () -> submitCommand("Open YouTube and search Iron Man JARVIS"));
        addStarterRow(wrap, R.drawable.ic_terminal, "Optimize Device Memory", "Trim background apps and free system RAM", () -> submitCommand("optimize memory"));

        starterWrap = wrap;
        chatContainer.addView(wrap);
        JarvisUi.animateFadeIn(wrap);
    }

    private void addStarterRow(LinearLayout parent, int iconRes, String title, String sub, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE, JarvisUi.HAIRLINE, 16), 16));
        row.setPadding(dp(12), dp(11), dp(14), dp(11));
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);

        View badge = JarvisUi.iconCircle(this, iconRes, JarvisUi.CYAN, Color.parseColor("#13223D"), 34);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        bLp.rightMargin = dp(12);
        row.addView(badge, bLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tTv = new TextView(this);
        tTv.setText(title);
        tTv.setTextColor(JarvisUi.TEXT_PRI);
        tTv.setTextSize(13f);
        tTv.setTypeface(JarvisUi.fontSemiBold(this));
        col.addView(tTv);

        TextView sTv = new TextView(this);
        sTv.setText(sub);
        sTv.setTextColor(JarvisUi.TEXT_SEC);
        sTv.setTextSize(11f);
        sTv.setTypeface(JarvisUi.fontMedium(this));
        col.addView(sTv);

        row.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            action.run();
        });
        parent.addView(row, lp);
    }

    private void removeStarterCards() {
        if (starterWrap != null && chatContainer != null) {
            chatContainer.removeView(starterWrap);
            starterWrap = null;
        }
    }

    private void showThinkingBubble() {
        removeThinkingBubble();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE, JarvisUi.HAIRLINE, 16));
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);

        TextView tv = new TextView(this);
        tv.setText("J.A.R.V.I.S. is thinking...");
        tv.setTextColor(JarvisUi.SKY);
        tv.setTextSize(12.5f);
        tv.setTypeface(JarvisUi.fontMedium(this));
        card.addView(tv);

        thinkingView = card;
        chatContainer.addView(card, lp);
        JarvisUi.animateFadeIn(card);
    }

    private void removeThinkingBubble() {
        if (thinkingView != null && chatContainer != null) {
            chatContainer.removeView(thinkingView);
            thinkingView = null;
        }
    }

    private void showQuickProviderSwitcher() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        sv.addView(box);

        JarvisUi.OptionGroup grp = new JarvisUi.OptionGroup(this);
        grp.addOption(box, JarvisPrefs.AI_FREE, R.drawable.ic_zap, "Free Unlimited AI", "Zero API key required");
        grp.addOption(box, JarvisPrefs.AI_GEMINI, R.drawable.ic_sparkles, "Google Gemini", "Native Gemini & Vision");
        grp.addOption(box, JarvisPrefs.AI_OPENAI, R.drawable.ic_sparkles, "OpenAI ChatGPT", "GPT-4o / o3-mini");
        grp.addOption(box, JarvisPrefs.AI_CLAUDE, R.drawable.ic_sparkles, "Anthropic Claude", "Claude 3.7 Sonnet / Haiku");
        grp.addOption(box, JarvisPrefs.AI_GROK, R.drawable.ic_sparkles, "xAI Grok", "Grok 3 / Grok Vision");
        grp.addOption(box, JarvisPrefs.AI_DEEPSEEK, R.drawable.ic_sparkles, "DeepSeek", "DeepSeek Chat / Reasoner");
        grp.addOption(box, JarvisPrefs.AI_QWEN, R.drawable.ic_sparkles, "Alibaba Qwen", "Qwen Max / Plus / Turbo");
        grp.addOption(box, JarvisPrefs.AI_GROQ, R.drawable.ic_zap, "Groq Ultra-Fast", "Llama 3.3 70B");
        grp.addOption(box, JarvisPrefs.AI_OPENROUTER, R.drawable.ic_orb, "OpenRouter", "All models & :free tier");
        grp.setSelectedKey(JarvisPrefs.getAiProvider(this));

        final Dialog[] holder = new Dialog[1];
        grp.setOnChangeListener(() -> {
            JarvisPrefs.setAiProvider(this, grp.getSelectedKey());
            if (subTitleTv != null) {
                subTitleTv.setText("NEURAL CORE • " + JarvisPrefs.getProviderLabel(grp.getSelectedKey()) + " ▾");
            }
            if (holder[0] != null) holder[0].dismiss();
            Toast.makeText(this, "Switched to " + JarvisPrefs.getProviderLabel(grp.getSelectedKey()), Toast.LENGTH_SHORT).show();
        });

        holder[0] = JarvisUi.showModal(this, "Switch Neural Engine", "Tap any provider to activate immediately", sv, null, null, "Close");
    }

    private void showHistoryDrawer() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        final Dialog[] holder = new Dialog[1];
        LinearLayout newBtn = JarvisUi.actionButton(this, R.drawable.ic_plus, "New Conversation", JarvisUi.BTN_PRIMARY, v -> {
            if (holder[0] != null) holder[0].dismiss();
            startNewChat();
        });
        LinearLayout.LayoutParams nbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        nbLp.bottomMargin = dp(12);
        content.addView(newBtn, nbLp);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);

        List<ChatSessionStore.SessionSummary> sessions = ChatSessionStore.listSessions(this);
        if (sessions.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No saved conversations yet.");
            empty.setTextColor(JarvisUi.TEXT_SEC);
            empty.setTextSize(12.5f);
            empty.setTypeface(JarvisUi.fontMedium(this));
            empty.setPadding(dp(4), dp(8), dp(4), dp(8));
            list.addView(empty);
        } else {
            for (ChatSessionStore.SessionSummary s : sessions) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                boolean active = s.id.equals(currentSessionId);
                row.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, active ? JarvisUi.SURFACE_ACTIVE : JarvisUi.SURFACE_ALT, active ? JarvisUi.SKY : JarvisUi.HAIRLINE, 12), 12));
                row.setPadding(dp(12), dp(10), dp(8), dp(10));
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(8);

                TextView tTv = new TextView(this);
                tTv.setText(s.title);
                tTv.setTextColor(JarvisUi.TEXT_PRI);
                tTv.setTextSize(13f);
                tTv.setTypeface(JarvisUi.fontSemiBold(this));
                tTv.setSingleLine(true);
                row.addView(tTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                android.widget.ImageView delIv = new android.widget.ImageView(this);
                delIv.setImageResource(R.drawable.ic_trash);
                delIv.setColorFilter(JarvisUi.ROSE);
                int p = dp(6);
                delIv.setPadding(p, p, p, p);
                delIv.setOnClickListener(v -> {
                    JarvisUi.haptic(v);
                    ChatSessionStore.deleteSession(this, s.id);
                    if (holder[0] != null) holder[0].dismiss();
                    showHistoryDrawer();
                });
                row.addView(delIv, new LinearLayout.LayoutParams(dp(30), dp(30)));

                row.setOnClickListener(v -> {
                    JarvisUi.haptic(v);
                    if (holder[0] != null) holder[0].dismiss();
                    loadChatSession(s.id);
                });
                list.addView(row, rLp);
            }
        }
        content.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(300)));
        holder[0] = JarvisUi.showModal(this, "Chat History", "Switch or start a new session", content, null, null, "Close");
    }

    private void startNewChat() {
        currentSessionId = ChatSessionStore.createSessionId();
        GeminiBrain.clearHistory();
        chatContainer.removeAllViews();
        appendLog("J.A.R.V.I.S.", "All systems initialized and ready, " + JarvisPrefs.getCallName(this) + ".", "#00F0FF", false);
        addStarterCards();
    }

    private void loadChatSession(String sessionId) {
        currentSessionId = sessionId;
        GeminiBrain.clearHistory();
        chatContainer.removeAllViews();
        removeStarterCards();
        List<ChatSessionStore.ChatMsg> msgs = ChatSessionStore.loadMessages(this, sessionId);
        if (msgs.isEmpty()) {
            startNewChat();
            return;
        }
        for (ChatSessionStore.ChatMsg m : msgs) {
            appendLog(m.tag, m.text, m.hexColor, false);
        }
    }

    private void showAttachPickerDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        final Dialog[] holder = new Dialog[1];
        LinearLayout galBtn = JarvisUi.actionButton(this, R.drawable.ic_image, "Pick Image from Gallery", JarvisUi.BTN_TONAL, v -> {
            if (holder[0] != null) holder[0].dismiss();
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.setType("image/*");
            startActivityForResult(Intent.createChooser(pick, "Select Image"), REQ_PICK_IMAGE);
        });
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        gLp.bottomMargin = dp(10);
        box.addView(galBtn, gLp);

        LinearLayout snapBtn = JarvisUi.actionButton(this, R.drawable.ic_zap, "Capture Live Screen Snap", JarvisUi.BTN_PRIMARY, v -> {
            if (holder[0] != null) holder[0].dismiss();
            Toast.makeText(this, "Capturing screen...", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                String b64 = ScreenVision.captureScreenshotBase64(this);
                runOnUiThread(() -> {
                    if (b64 != null && !b64.isEmpty()) {
                        pendingImageB64 = b64;
                        attachPreviewLabel.setText("Live Screen Snap attached");
                        attachPreviewBar.setVisibility(View.VISIBLE);
                    } else {
                        Toast.makeText(this, "Screen capture unavailable", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        });
        box.addView(snapBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        holder[0] = JarvisUi.showModal(this, "Attach Visual Context", "Send an image or screenshot to Vision AI", box, null, null, "Cancel");
    }

    private void clearAttachment() {
        pendingImageB64 = null;
        if (attachPreviewBar != null) attachPreviewBar.setVisibility(View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final android.net.Uri uri = data.getData();
            new Thread(() -> {
                try (java.io.InputStream is = getContentResolver().openInputStream(uri)) {
                    android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(is);
                    if (bmp != null) {
                        int maxDim = 960;
                        int w = bmp.getWidth(), h = bmp.getHeight();
                        if (w > maxDim || h > maxDim) {
                            float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                            bmp = android.graphics.Bitmap.createScaledBitmap(bmp, Math.round(w * scale), Math.round(h * scale), true);
                        }
                        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, bos);
                        String b64 = android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP);
                        runOnUiThread(() -> {
                            pendingImageB64 = b64;
                            attachPreviewLabel.setText("Gallery Image attached");
                            attachPreviewBar.setVisibility(View.VISIBLE);
                        });
                    }
                } catch (Throwable ignored) {}
            }).start();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopInAppListening();
        try { unregisterReceiver(serviceReceiver); } catch (Throwable ignored) {}
        handler.removeCallbacks(telemetryTicker);
    }
}
