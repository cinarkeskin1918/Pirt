package com.jarvis.ai;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SettingsActivity extends Activity {

    private EditText apiKeyEt, modelEt, callNameEt, pinEt, phraseEt, customUrlEt, devWsEt;
    private JarvisUi.OptionGroup execGroup, engineGroup, pitchGroup, voiceGroup, langGroup, wakeGroup, doubleTapGroup;
    private JarvisUi.ToggleRow fallbackToggle, voiceToggle, orbToggle, shieldToggle;
    private JarvisUi.ToggleRow androVisionToggle, androGateToggle, androHudExclToggle, androMcpToggle;
    private JarvisUi.ToggleRow devAgentToggle, devAutoApproveToggle, sfxToggle;

    private TextView adbStatusTv, apiKeyLabelTv, customUrlLabelTv, aiTestStatusTv, activeLocalVoiceTv, keyShowBtn, keyPasteBtn;
    private LinearLayout apiKeyHeaderRow;
    private boolean apiKeyVisible = false;
    private LinearLayout providerRow, modelPresetsRow, tabBarRow;
    private final LinearLayout[] tabPanels = new LinearLayout[5];
    private final LinearLayout[] tabBtns = new LinearLayout[5];
    private final TextView[] tabTexts = new TextView[5];
    private final ImageView[] tabIcons = new ImageView[5];

    private String selectedProvider;
    private TextToSpeech galleryTts;
    private int headerTapCount = 0;
    private long lastHeaderTapMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        RootShell.init(this);
        JarvisUi.initFonts(this);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(JarvisUi.VOID);

        // 1. Flagship Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(16), dp(12), dp(16), dp(10));
        topBar.setBackgroundColor(Color.parseColor("#070B16"));

        FrameLayout backWrap = new FrameLayout(this);
        backWrap.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12), 12));
        backWrap.setClickable(true);
        backWrap.setOnClickListener(v -> finish());
        ImageView backIv = new ImageView(this);
        backIv.setImageResource(R.drawable.ic_back);
        backIv.setColorFilter(JarvisUi.TEXT_PRI);
        int bp = dp(9);
        backIv.setPadding(bp, bp, bp, bp);
        backWrap.addView(backIv, new FrameLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        bLp.rightMargin = dp(12);
        topBar.addView(backWrap, bLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView header = new TextView(this);
        header.setText("Settings");
        header.setTextColor(JarvisUi.TEXT_PRI);
        header.setTextSize(19f);
        header.setTypeface(JarvisUi.fontBold(this));
        header.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (now - lastHeaderTapMs > 2000L) headerTapCount = 0;
            lastHeaderTapMs = now;
            headerTapCount++;
            if (headerTapCount >= 7) {
                headerTapCount = 0;
                VaultLoader.openCredit(this);
            }
        });
        titleCol.addView(header);

        TextView subHeader = new TextView(this);
        subHeader.setText("J.A.R.V.I.S. Core Configuration");
        subHeader.setTextColor(JarvisUi.TEXT_SEC);
        subHeader.setTextSize(11.5f);
        subHeader.setTypeface(JarvisUi.fontMedium(this));
        titleCol.addView(subHeader);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView verBadge = new TextView(this);
        verBadge.setText("v9.0.0");
        verBadge.setTextColor(JarvisUi.CYAN);
        verBadge.setTextSize(11f);
        verBadge.setTypeface(JarvisUi.fontMono(this));
        verBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        verBadge.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ACTIVE, Color.parseColor("#1A365D"), 12));
        topBar.addView(verBadge);
        outer.addView(topBar);

        // 2. Segmented Tab Bar with Icons
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setBackgroundColor(Color.parseColor("#070B16"));
        tabBarRow = new LinearLayout(this);
        tabBarRow.setOrientation(LinearLayout.HORIZONTAL);
        tabBarRow.setPadding(dp(16), dp(2), dp(16), dp(12));

        String[] tabNames = {"Neural", "System", "Voice", "Orb", "Security"};
        int[] tabIconRes = {R.drawable.ic_sparkles, R.drawable.ic_terminal, R.drawable.ic_volume, R.drawable.ic_orb, R.drawable.ic_lock};

        for (int i = 0; i < tabNames.length; i++) {
            final int idx = i;
            LinearLayout tb = new LinearLayout(this);
            tb.setOrientation(LinearLayout.HORIZONTAL);
            tb.setGravity(Gravity.CENTER_VERTICAL);
            tb.setPadding(dp(13), 0, dp(14), 0);
            tb.setClickable(true);
            tb.setFocusable(true);
            tb.setOnClickListener(v -> {
                JarvisUi.haptic(v);
                selectTab(idx);
            });

            ImageView iv = new ImageView(this);
            iv.setImageResource(tabIconRes[i]);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(15), dp(15));
            iLp.rightMargin = dp(6);
            tb.addView(iv, iLp);

            TextView tv = new TextView(this);
            tv.setText(tabNames[i]);
            tv.setTextSize(12.5f);
            tv.setTypeface(JarvisUi.fontSemiBold(this));
            tb.addView(tv);

            tabBtns[i] = tb;
            tabIcons[i] = iv;
            tabTexts[i] = tv;
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            tLp.rightMargin = dp(8);
            tabBarRow.addView(tb, tLp);
        }
        tabScroll.addView(tabBarRow);
        outer.addView(tabScroll);

        // 3. Content ScrollView
        ScrollView scroll = new ScrollView(this);
        LinearLayout contentWrap = new LinearLayout(this);
        contentWrap.setOrientation(LinearLayout.VERTICAL);
        contentWrap.setPadding(dp(16), dp(12), dp(16), dp(20));
        for (int i = 0; i < tabPanels.length; i++) {
            tabPanels[i] = new LinearLayout(this);
            tabPanels[i].setOrientation(LinearLayout.VERTICAL);
            contentWrap.addView(tabPanels[i]);
        }

        buildNeuralTab(tabPanels[0]);
        buildSystemTab(tabPanels[1]);
        buildVoiceTab(tabPanels[2]);
        buildOrbTab(tabPanels[3]);
        buildSecurityTab(tabPanels[4]);

        scroll.addView(contentWrap);
        outer.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 4. Sticky Bottom Save Bar
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(Color.parseColor("#070B16"));
        bottomBar.setPadding(dp(16), dp(10), dp(16), dp(12));
        LinearLayout saveBtn = JarvisUi.actionButton(this, R.drawable.ic_check, "Done & Apply", JarvisUi.BTN_PRIMARY, v -> saveAndClose());
        bottomBar.addView(saveBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        outer.addView(bottomBar);

        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets sys = insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        selectTab(0);
        setContentView(outer);
    }

    private void selectTab(int idx) {
        for (int i = 0; i < tabPanels.length; i++) {
            boolean active = (i == idx);
            tabPanels[i].setVisibility(active ? View.VISIBLE : View.GONE);
            if (active) JarvisUi.animateFadeIn(tabPanels[i]);
            tabBtns[i].setBackground(JarvisUi.ripple(
                this,
                JarvisUi.cardBg(this, active ? JarvisUi.CYAN : JarvisUi.SURFACE, active ? JarvisUi.CYAN : JarvisUi.HAIRLINE, 18),
                18
            ));
            int fg = active ? JarvisUi.VOID : JarvisUi.TEXT_SEC;
            tabTexts[i].setTextColor(fg);
            tabIcons[i].setColorFilter(fg);
        }
    }

    private void buildNeuralTab(LinearLayout parent) {
        LinearLayout cNeural = JarvisUi.sectionCard(this, parent, "AI NEURAL CORE", R.drawable.ic_sparkles);
        selectedProvider = JarvisPrefs.getAiProvider(this);

        addLabel(cNeural, "Select Intelligence Provider");
        HorizontalScrollView provScroll = new HorizontalScrollView(this);
        provScroll.setHorizontalScrollBarEnabled(false);
        providerRow = new LinearLayout(this);
        providerRow.setOrientation(LinearLayout.HORIZONTAL);
        providerRow.setPadding(0, dp(4), 0, dp(8));
        provScroll.addView(providerRow);
        cNeural.addView(provScroll);

        apiKeyHeaderRow = new LinearLayout(this);
        apiKeyHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        apiKeyHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        apiKeyHeaderRow.setPadding(0, dp(10), 0, dp(5));

        apiKeyLabelTv = new TextView(this);
        apiKeyLabelTv.setText("API Key");
        apiKeyLabelTv.setTextColor(JarvisUi.TEXT_SEC);
        apiKeyLabelTv.setTextSize(12f);
        apiKeyLabelTv.setTypeface(JarvisUi.fontSemiBold(this));
        apiKeyHeaderRow.addView(apiKeyLabelTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        keyShowBtn = new TextView(this);
        keyShowBtn.setText("Show");
        keyShowBtn.setTextColor(JarvisUi.SKY);
        keyShowBtn.setTextSize(11f);
        keyShowBtn.setTypeface(JarvisUi.fontSemiBold(this));
        keyShowBtn.setPadding(dp(10), dp(3), dp(10), dp(3));
        keyShowBtn.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 8), 8));
        keyShowBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            apiKeyVisible = !apiKeyVisible;
            apiKeyEt.setInputType(apiKeyVisible
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
            apiKeyEt.setTypeface(JarvisUi.fontMedium(this));
            apiKeyEt.setSelection(apiKeyEt.getText().length());
            keyShowBtn.setText(apiKeyVisible ? "Hide" : "Show");
        });
        LinearLayout.LayoutParams ksLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ksLp.rightMargin = dp(6);
        apiKeyHeaderRow.addView(keyShowBtn, ksLp);

        keyPasteBtn = new TextView(this);
        keyPasteBtn.setText("Paste");
        keyPasteBtn.setTextColor(JarvisUi.TEXT_PRI);
        keyPasteBtn.setTextSize(11f);
        keyPasteBtn.setTypeface(JarvisUi.fontSemiBold(this));
        keyPasteBtn.setPadding(dp(10), dp(3), dp(10), dp(3));
        keyPasteBtn.setBackground(JarvisUi.ripple(this, JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 8), 8));
        keyPasteBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (cs != null) {
                    apiKeyEt.setText(cs.toString().trim());
                    Toast.makeText(this, "API key pasted", Toast.LENGTH_SHORT).show();
                }
            }
        });
        apiKeyHeaderRow.addView(keyPasteBtn);
        cNeural.addView(apiKeyHeaderRow);

        apiKeyEt = makeInput(JarvisPrefs.getProviderApiKey(this, selectedProvider), false);
        apiKeyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        apiKeyEt.setTypeface(JarvisUi.fontMedium(this));
        cNeural.addView(apiKeyEt);

        customUrlLabelTv = addLabelRet(cNeural, "Custom OpenAI Base URL");
        customUrlEt = makeInput(JarvisPrefs.getCustomBaseUrl(this), false);
        cNeural.addView(customUrlEt);

        addLabel(cNeural, "Model Identifier");
        modelEt = makeInput(JarvisPrefs.getProviderModel(this, selectedProvider), false);
        cNeural.addView(modelEt);

        HorizontalScrollView presetScroll = new HorizontalScrollView(this);
        presetScroll.setHorizontalScrollBarEnabled(false);
        modelPresetsRow = new LinearLayout(this);
        modelPresetsRow.setOrientation(LinearLayout.HORIZONTAL);
        modelPresetsRow.setPadding(0, dp(8), 0, dp(6));
        presetScroll.addView(modelPresetsRow);
        cNeural.addView(presetScroll);

        callNameEt = addField(cNeural, "Your Title / Name", JarvisPrefs.getCallName(this), false);

        LinearLayout spacer = new LinearLayout(this);
        spacer.setOrientation(LinearLayout.VERTICAL);
        spacer.setPadding(0, dp(10), 0, 0);
        fallbackToggle = new JarvisUi.ToggleRow(
            this, spacer, R.drawable.ic_zap,
            "Auto-Fallback to Free AI",
            "Switch to Free Unlimited AI if a keyed model fails",
            JarvisPrefs.isAutoFallbackFree(this)
        );
        cNeural.addView(spacer);

        aiTestStatusTv = new TextView(this);
        aiTestStatusTv.setTextColor(JarvisUi.TEXT_SEC);
        aiTestStatusTv.setTextSize(11.5f);
        aiTestStatusTv.setTypeface(JarvisUi.fontMono(this));
        aiTestStatusTv.setPadding(0, dp(4), 0, dp(6));
        cNeural.addView(aiTestStatusTv);

        LinearLayout testBtn = JarvisUi.actionButton(this, R.drawable.ic_sparkles, "Test Neural Connection", JarvisUi.BTN_TONAL, v -> {
            String curProv = selectedProvider;
            String curKey = apiKeyEt.getText().toString().trim();
            String curModel = modelEt.getText().toString().trim();
            String curUrl = customUrlEt.getText().toString().trim();
            aiTestStatusTv.setTextColor(JarvisUi.CYAN);
            aiTestStatusTv.setText("Connecting to " + JarvisPrefs.getProviderLabel(curProv) + "...");
            new Thread(() -> {
                String res = GeminiBrain.testConnection(this, curProv, curKey, curModel, curUrl);
                runOnUiThread(() -> {
                    aiTestStatusTv.setTextColor(res.startsWith("OK:") ? JarvisUi.EMERALD : JarvisUi.AMBER);
                    aiTestStatusTv.setText(res);
                });
            }).start();
        });
        cNeural.addView(testBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        refreshProviderUi();
    }

    private void buildSystemTab(LinearLayout parent) {
        LinearLayout cExec = JarvisUi.sectionCard(this, parent, "PRIVILEGE & EXECUTION ENGINE", R.drawable.ic_terminal);
        adbStatusTv = new TextView(this);
        adbStatusTv.setText("Checking privilege status...");
        adbStatusTv.setTextColor(JarvisUi.TEXT_SEC);
        adbStatusTv.setTextSize(12f);
        adbStatusTv.setTypeface(JarvisUi.fontMono(this));
        adbStatusTv.setPadding(dp(12), dp(8), dp(12), dp(8));
        adbStatusTv.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12));
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.bottomMargin = dp(10);
        cExec.addView(adbStatusTv, stLp);
        refreshPrivilegeStatus();

        execGroup = new JarvisUi.OptionGroup(this);
        execGroup.addOption(cExec, JarvisPrefs.EXEC_MODE_AUTO, R.drawable.ic_zap, "Auto Routing", "Prefer Root (su), fall back to In-App ADB");
        execGroup.addOption(cExec, JarvisPrefs.EXEC_MODE_ROOT, R.drawable.ic_shield, "Root Only (su)", "Direct uid=0 superuser execution");
        execGroup.addOption(cExec, JarvisPrefs.EXEC_MODE_ADB, R.drawable.ic_terminal, "Non-Root (In-App ADB)", "Local Wireless ADB shell without external apps");
        execGroup.setSelectedKey(JarvisPrefs.getExecMode(this));

        LinearLayout adbBtn = JarvisUi.actionButton(this, R.drawable.ic_terminal, "Wireless ADB Setup Wizard", JarvisUi.BTN_TONAL, v -> showAdbSetupDialog());
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        abLp.topMargin = dp(4);
        cExec.addView(adbBtn, abLp);

        LinearLayout cAndroDive = JarvisUi.sectionCard(this, parent, "ANDRODIVE AUTONOMOUS ENGINE", R.drawable.ic_zap);
        androVisionToggle = new JarvisUi.ToggleRow(this, cAndroDive, R.drawable.ic_sparkles, "Hybrid Vision + UI Tree", "Send live compressed screen frames to Vision AI", JarvisPrefs.isAndroDiveVisionEnabled(this));
        androGateToggle = new JarvisUi.ToggleRow(this, cAndroDive, R.drawable.ic_shield, "Destructive Action Gate", "Pause for human Confirm? before risky actions", JarvisPrefs.isAndroDiveConfirmGate(this));
        androHudExclToggle = new JarvisUi.ToggleRow(this, cAndroDive, R.drawable.ic_orb, "Exclude Live HUD", "Hide floating HUD during screen capture", JarvisPrefs.isAndroDiveHudExclude(this));
        androMcpToggle = new JarvisUi.ToggleRow(this, cAndroDive, R.drawable.ic_terminal, "Local MCP Server", "Expose JSON-RPC tools at 127.0.0.1:8765", JarvisPrefs.isAndroDiveMcpEnabled(this));

        LinearLayout docBtn = JarvisUi.actionButton(this, R.drawable.ic_zap, "Run AndroDive Doctor & Bench", JarvisUi.BTN_TONAL, v -> showAndroDiveDoctorDialog());
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        dbLp.topMargin = dp(4);
        cAndroDive.addView(docBtn, dbLp);

        LinearLayout cDev = JarvisUi.sectionCard(this, parent, "DEV AGENT & ROOT TERMINAL (OPTIONAL)", R.drawable.ic_terminal);
        devAgentToggle = new JarvisUi.ToggleRow(this, cDev, R.drawable.ic_terminal, "Enable Dev Agent & Terminal", "Show Chat | Dev Agent | Terminal switcher on HUD", JarvisPrefs.isDevAgentEnabled(this));
        devAutoApproveToggle = new JarvisUi.ToggleRow(this, cDev, R.drawable.ic_zap, "Full Auto Root Power", "Skip confirmation prompt before shell/file edits", JarvisPrefs.isDevAutoApprove(this));
        devWsEt = addField(cDev, "Default Workspace Path", JarvisPrefs.getDevWorkspace(this), false);
    }

    private void buildVoiceTab(LinearLayout parent) {
        LinearLayout cVoice = JarvisUi.sectionCard(this, parent, "VOICE SYNTHESIS ENGINE", R.drawable.ic_volume);
        engineGroup = new JarvisUi.OptionGroup(this);
        engineGroup.addOption(cVoice, JarvisPrefs.VOICE_ENGINE_UNLIMITED, R.drawable.ic_sparkles, "Unlimited Free (EN + বাংলা)", "Natural streaming TTS with zero API quota");
        engineGroup.addOption(cVoice, JarvisPrefs.VOICE_ENGINE_CLOUD, R.drawable.ic_volume, "Gemini Cloud Studio", "High-fidelity studio voices (10/day free tier)");
        engineGroup.addOption(cVoice, JarvisPrefs.VOICE_ENGINE_LOCAL, R.drawable.ic_mic, "Google Neural / Offline TTS", "On-device or Google HD voices from gallery");
        engineGroup.setSelectedKey(JarvisPrefs.getVoiceEngine(this));

        addLabel(cVoice, "Unlimited Free Voice Tone");
        pitchGroup = new JarvisUi.OptionGroup(this);
        pitchGroup.addOption(cVoice, "0.78", R.drawable.ic_volume, "Deep Male J.A.R.V.I.S.", "Rich low-pitch British authority (0.78x)");
        pitchGroup.addOption(cVoice, "0.86", R.drawable.ic_volume, "Crisp Male", "Balanced natural male clarity (0.86x)");
        pitchGroup.addOption(cVoice, "1.00", R.drawable.ic_volume, "Original Natural", "Unmodified standard pitch (1.0x)");
        float curPitch = JarvisPrefs.getFreeTtsPitch(this);
        pitchGroup.setSelectedKey(curPitch <= 0.81f ? "0.78" : (curPitch <= 0.93f ? "0.86" : "1.00"));

        activeLocalVoiceTv = new TextView(this);
        activeLocalVoiceTv.setTextColor(JarvisUi.SKY);
        activeLocalVoiceTv.setTextSize(12f);
        activeLocalVoiceTv.setTypeface(JarvisUi.fontMedium(this));
        activeLocalVoiceTv.setPadding(0, dp(4), 0, dp(8));
        updateActiveVoiceLabel();
        cVoice.addView(activeLocalVoiceTv);

        LinearLayout galBtn = JarvisUi.actionButton(this, R.drawable.ic_volume, "Browse Google Neural Voices", JarvisUi.BTN_TONAL, v -> showVoiceGalleryDialog());
        cVoice.addView(galBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        LinearLayout cCloud = JarvisUi.sectionCard(this, parent, "CLOUD PROFILE & INPUT", R.drawable.ic_mic);
        addLabel(cCloud, "Gemini Studio Profile");
        voiceGroup = new JarvisUi.OptionGroup(this);
        voiceGroup.addOption(cCloud, "Charon", R.drawable.ic_mic, "Charon", "Deep British authority");
        voiceGroup.addOption(cCloud, "Orus", R.drawable.ic_mic, "Orus", "Calm & composed");
        voiceGroup.addOption(cCloud, "Fenrir", R.drawable.ic_mic, "Fenrir", "Crisp & strong");
        voiceGroup.addOption(cCloud, "Puck", R.drawable.ic_mic, "Puck", "Fast & energetic");
        voiceGroup.addOption(cCloud, "Kore", R.drawable.ic_mic, "Kore", "Balanced neutral");
        voiceGroup.setSelectedKey(JarvisPrefs.getTtsVoice(this));

        addLabel(cCloud, "Speech Recognition Language");
        langGroup = new JarvisUi.OptionGroup(this);
        langGroup.addOption(cCloud, "auto", R.drawable.ic_sparkles, "Auto-Detect", "Detects English & Bengali automatically");
        langGroup.addOption(cCloud, "en-US", R.drawable.ic_mic, "English (en-US)", "Optimized for English voice commands");
        langGroup.addOption(cCloud, "bn-BD", R.drawable.ic_mic, "বাংলা (bn-BD)", "Optimized for Bengali speech");
        langGroup.setSelectedKey(JarvisPrefs.getVoiceLang(this));

        voiceToggle = new JarvisUi.ToggleRow(this, cCloud, R.drawable.ic_volume, "Spoken Replies (TTS)", "Read J.A.R.V.I.S. responses aloud", JarvisPrefs.isVoiceReplyEnabled(this));
        sfxToggle = new JarvisUi.ToggleRow(this, cCloud, R.drawable.ic_zap, "HUD Sound Effects", "Subtle sci-fi chimes on wake, send & completion", JarvisPrefs.isSfxEnabled(this));

        LinearLayout testVoiceBtn = JarvisUi.actionButton(this, R.drawable.ic_volume, "Test Active Voice", JarvisUi.BTN_TONAL, v -> {
            JarvisPrefs.setTtsVoice(this, voiceGroup.getSelectedKey());
            JarvisPrefs.setVoiceEngine(this, engineGroup.getSelectedKey());
            JarvisPrefs.setFreeTtsPitch(this, Float.parseFloat(pitchGroup.getSelectedKey()));
            Intent svc = new Intent(this, JarvisService.class);
            svc.setAction(JarvisService.ACTION_SPEAK);
            svc.putExtra(JarvisService.EXTRA_TEXT, "All systems online and operational, " + callNameEt.getText().toString().trim() + ".");
            startForegroundService(svc);
        });
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        tvLp.topMargin = dp(4);
        cCloud.addView(testVoiceBtn, tvLp);
    }

    private void buildOrbTab(LinearLayout parent) {
        LinearLayout cOrb = JarvisUi.sectionCard(this, parent, "WAKE WORD & FLOATING ORB", R.drawable.ic_orb);
        addLabel(cOrb, "Wake Word Detection (\"Jarvis\")");
        wakeGroup = new JarvisUi.OptionGroup(this);
        wakeGroup.addOption(cOrb, JarvisPrefs.WAKE_OFF, R.drawable.ic_mic, "Manual Tap Only", "Zero background mic drain — saves battery");
        wakeGroup.addOption(cOrb, JarvisPrefs.WAKE_SCREEN_ON, R.drawable.ic_orb, "Screen-On Only", "Listen when screen is active");
        wakeGroup.addOption(cOrb, JarvisPrefs.WAKE_ALWAYS_ON, R.drawable.ic_zap, "Always-On (Locked & Unlocked)", "Hands-free wake word even when locked");
        wakeGroup.setSelectedKey(JarvisPrefs.getWakeMode(this));

        orbToggle = new JarvisUi.ToggleRow(this, cOrb, R.drawable.ic_orb, "Floating Orb Overlay", "Draggable quick-access orb over any app", JarvisPrefs.isOrbEnabled(this));

        addLabel(cOrb, "Orb Double-Tap Action");
        doubleTapGroup = new JarvisUi.OptionGroup(this);
        doubleTapGroup.addOption(cOrb, JarvisPrefs.DOUBLE_TAP_QUICK_BOX, R.drawable.ic_terminal, "Quick-Command Box", "Open instant text/command popup");
        doubleTapGroup.addOption(cOrb, JarvisPrefs.DOUBLE_TAP_TORCH, R.drawable.ic_zap, "Toggle Flashlight", "Instant hardware torch on/off");
        doubleTapGroup.addOption(cOrb, JarvisPrefs.DOUBLE_TAP_HUD, R.drawable.ic_sparkles, "Open Full HUD", "Launch J.A.R.V.I.S. main interface");
        doubleTapGroup.setSelectedKey(JarvisPrefs.getOrbDoubleTapAction(this));
    }

    private void buildSecurityTab(LinearLayout parent) {
        LinearLayout cSec = JarvisUi.sectionCard(this, parent, "SECURITY & VOICE UNLOCK", R.drawable.ic_lock);
        shieldToggle = new JarvisUi.ToggleRow(this, cSec, R.drawable.ic_shield, "Root Safety Shield", "Confirm before destructive shell commands", JarvisPrefs.isSafetyShieldEnabled(this));
        pinEt = addField(cSec, "Device Unlock PIN", JarvisPrefs.getUnlockPin(this), true);
        phraseEt = addField(cSec, "Voice Unlock Passphrase", JarvisPrefs.getUnlockPassphrase(this), false);

        LinearLayout cMem = JarvisUi.sectionCard(this, parent, "STORAGE & MAINTENANCE", R.drawable.ic_shield);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout clearMemBtn = JarvisUi.actionButton(this, 0, "Clear Memory", JarvisUi.BTN_TONAL, v -> {
            JarvisMemory.clearAll(this);
            Toast.makeText(this, "Long-term memory cleared", Toast.LENGTH_SHORT).show();
        });
        LinearLayout clearCacheBtn = JarvisUi.actionButton(this, 0, "Clear Voice Cache", JarvisUi.BTN_DANGER, v -> {
            GeminiTts.clearCache(this);
            Toast.makeText(this, "Voice cache cleared", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        l1.rightMargin = dp(8);
        row.addView(clearMemBtn, l1);
        row.addView(clearCacheBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));
        cMem.addView(row);
    }

    private void updateActiveVoiceLabel() {
        if (activeLocalVoiceTv == null) return;
        String en = JarvisPrefs.getLocalEnVoice(this);
        String bn = JarvisPrefs.getLocalBnVoice(this);
        activeLocalVoiceTv.setText(
            "Active Gallery: " + (en.isEmpty() ? "Default EN" : shortVoiceName(en))
            + "  •  " + (bn.isEmpty() ? "Default বাংলা" : shortVoiceName(bn))
        );
    }

    private String shortVoiceName(String full) {
        int idx = full.lastIndexOf('-');
        return (idx > 0 && idx + 1 < full.length()) ? full.substring(idx + 1) : full;
    }

    private void showVoiceGalleryDialog() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        TextView loading = new TextView(this);
        loading.setText("Loading Google Neural Voices...");
        loading.setTextColor(JarvisUi.TEXT_SEC);
        loading.setTextSize(12.5f);
        loading.setTypeface(JarvisUi.fontMedium(this));
        wrap.addView(loading);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        wrap.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(340)));

        JarvisUi.showModal(this, "Google Neural Voices", "Preview and activate EN or বাংলা voices", wrap, null, null, "Close");

        galleryTts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS || galleryTts == null) return;
            List<Voice> picked = new ArrayList<>();
            try {
                for (Voice v : galleryTts.getVoices()) {
                    String lang = v.getLocale().getLanguage();
                    if (("en".equals(lang) || "bn".equals(lang)) && v.getQuality() >= Voice.QUALITY_NORMAL) {
                        picked.add(v);
                    }
                }
                Collections.sort(picked, (a, b) -> Integer.compare(voiceScore(b), voiceScore(a)));
            } catch (Throwable ignored) {}

            runOnUiThread(() -> {
                loading.setVisibility(picked.isEmpty() ? View.VISIBLE : View.GONE);
                if (picked.isEmpty()) {
                    loading.setText("No extra system voices found.");
                    return;
                }
                populateVoiceRows(list, picked);
            });
        });
    }

    private void populateVoiceRows(LinearLayout list, List<Voice> picked) {
        list.removeAllViews();
        boolean localActive = JarvisPrefs.VOICE_ENGINE_LOCAL.equals(JarvisPrefs.getVoiceEngine(this));
        for (Voice v : picked) {
            boolean isBn = "bn".equals(v.getLocale().getLanguage());
            String selected = isBn ? JarvisPrefs.getLocalBnVoice(this) : JarvisPrefs.getLocalEnVoice(this);
            boolean isSel = v.getName().equals(selected);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(JarvisUi.cardBg(this, isSel ? JarvisUi.SURFACE_ACTIVE : JarvisUi.SURFACE_ALT, isSel ? JarvisUi.SKY : JarvisUi.HAIRLINE, 12));
            row.setPadding(dp(12), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);

            TextView lbl = new TextView(this);
            String country = v.getLocale().getCountry();
            String tag = (isBn ? "[বাংলা" : "[EN") + (country.isEmpty() ? "] " : "-" + country + "] ")
                + shortVoiceName(v.getName()) + (v.isNetworkConnectionRequired() ? " • HD" : " • Offline");
            lbl.setText(tag + (isSel && localActive ? " ✓" : ""));
            lbl.setTextColor(JarvisUi.TEXT_PRI);
            lbl.setTextSize(12.5f);
            lbl.setTypeface(JarvisUi.fontSemiBold(this));
            row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout prev = JarvisUi.actionButton(this, 0, "▶", JarvisUi.BTN_TONAL, x -> {
                Intent svc = new Intent(this, JarvisService.class);
                svc.setAction(JarvisService.ACTION_PREVIEW_LOCAL);
                svc.putExtra(JarvisService.EXTRA_VOICE_NAME, v.getName());
                svc.putExtra(JarvisService.EXTRA_TEXT, isBn ? "সব সিস্টেম চালু আছে স্যার।" : "All systems online and operational, Sir.");
                startForegroundService(svc);
            });
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(44), dp(32));
            pLp.rightMargin = dp(6);
            row.addView(prev, pLp);

            boolean activeNow = isSel && localActive;
            LinearLayout useBtn = JarvisUi.actionButton(this, 0, activeNow ? "Active" : "Use", activeNow ? JarvisUi.BTN_PRIMARY : JarvisUi.BTN_TONAL, x -> {
                if (isBn) JarvisPrefs.setLocalBnVoice(this, v.getName());
                else JarvisPrefs.setLocalEnVoice(this, v.getName());
                JarvisPrefs.setVoiceEngine(this, JarvisPrefs.VOICE_ENGINE_LOCAL);
                engineGroup.setSelectedKey(JarvisPrefs.VOICE_ENGINE_LOCAL);
                Intent svc = new Intent(this, JarvisService.class);
                svc.setAction(JarvisService.ACTION_UPDATE);
                startForegroundService(svc);
                updateActiveVoiceLabel();
                populateVoiceRows(list, picked);
                Toast.makeText(this, "Activated: " + tag, Toast.LENGTH_SHORT).show();
            });
            row.addView(useBtn, new LinearLayout.LayoutParams(dp(68), dp(32)));
            list.addView(row, rLp);
        }
    }

    private void showAndroDiveDoctorDialog() {
        TextView tv = new TextView(this);
        tv.setText("Running AndroDive Doctor & Latency Bench...");
        tv.setTextColor(JarvisUi.CYAN);
        tv.setTextSize(12f);
        tv.setTypeface(JarvisUi.fontMono(this));
        tv.setPadding(dp(12), dp(12), dp(12), dp(12));
        tv.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12));

        JarvisUi.showModal(this, "AndroDive Doctor & Bench", "Live hardware, capture & shell diagnostics", tv, null, null, "Close");
        new Thread(() -> {
            String report = AndroDiveEngine.runDoctorAndBenchText(this);
            runOnUiThread(() -> tv.setText(report));
        }).start();
    }

    private void showAdbSetupDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView info = new TextView(this);
        info.setText("Grant full shell power on non-rooted phones via In-App Wireless ADB:\n\n"
            + "1. Enable Developer Options → Wireless Debugging (or ADB TCP 5555).\n"
            + "2. Enter the port below and tap Connect.\n"
            + "3. Tap 'Allow' on Android's debugging prompt.");
        info.setTextColor(JarvisUi.TEXT_SEC);
        info.setTextSize(12.5f);
        info.setTypeface(JarvisUi.fontMedium(this));
        box.addView(info);

        EditText portEt = makeInput(String.valueOf(JarvisPrefs.getAdbPort(this)), false);
        portEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pLp.topMargin = dp(12);
        box.addView(portEt, pLp);

        TextView resTv = new TextView(this);
        resTv.setTextColor(JarvisUi.CYAN);
        resTv.setTextSize(12f);
        resTv.setTypeface(JarvisUi.fontMono(this));
        resTv.setPadding(0, dp(8), 0, dp(4));
        box.addView(resTv);

        LinearLayout devBtn = JarvisUi.actionButton(this, R.drawable.ic_settings, "Open Developer Options", JarvisUi.BTN_TONAL, v -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (Throwable t) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        dLp.topMargin = dp(8);
        box.addView(devBtn, dLp);

        JarvisUi.showModal(this, "Wireless ADB Setup", "Pure-Java local ADB bridge (uid=2000)", box, "Connect", v -> {
            int port = 5555;
            try { port = Integer.parseInt(portEt.getText().toString().trim()); } catch (Exception ignored) {}
            JarvisPrefs.setAdbPort(this, port);
            resTv.setText("Connecting to 127.0.0.1:" + port + "...");
            new Thread(() -> {
                RootShell.ExecResult r = AdbBridge.exec(this, "id", 8000);
                runOnUiThread(() -> {
                    if (r.exitCode == 0 && r.stdout != null && r.stdout.contains("uid=")) {
                        resTv.setTextColor(JarvisUi.EMERALD);
                        resTv.setText("CONNECTED: " + r.stdout);
                        RootShell.invalidatePrivilegeCache();
                        refreshPrivilegeStatus();
                    } else {
                        resTv.setTextColor(JarvisUi.AMBER);
                        resTv.setText("Failed: " + r.combined());
                    }
                });
            }).start();
        }, "Close");
    }

    private void addLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(JarvisUi.TEXT_SEC);
        tv.setTextSize(12f);
        tv.setTypeface(JarvisUi.fontSemiBold(this));
        tv.setPadding(0, dp(10), 0, dp(5));
        parent.addView(tv);
    }

    private TextView addLabelRet(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(JarvisUi.TEXT_SEC);
        tv.setTextSize(12f);
        tv.setTypeface(JarvisUi.fontSemiBold(this));
        tv.setPadding(0, dp(10), 0, dp(5));
        parent.addView(tv);
        return tv;
    }

    private EditText addField(LinearLayout parent, String label, String value, boolean isPassword) {
        addLabel(parent, label);
        EditText et = makeInput(value, isPassword);
        parent.addView(et);
        return et;
    }

    private EditText makeInput(String value, boolean isPassword) {
        EditText et = new EditText(this);
        et.setText(value);
        et.setTextColor(JarvisUi.TEXT_PRI);
        et.setTextSize(13.5f);
        et.setTypeface(JarvisUi.fontMedium(this));
        if (isPassword) {
            et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        }
        et.setBackground(JarvisUi.cardBg(this, JarvisUi.SURFACE_ALT, JarvisUi.HAIRLINE, 12));
        et.setPadding(dp(14), dp(11), dp(14), dp(11));
        return et;
    }

    private void refreshProviderUi() {
        String[] providers = {
            JarvisPrefs.AI_FREE, JarvisPrefs.AI_GEMINI, JarvisPrefs.AI_OPENAI,
            JarvisPrefs.AI_CLAUDE, JarvisPrefs.AI_GROK, JarvisPrefs.AI_DEEPSEEK,
            JarvisPrefs.AI_QWEN, JarvisPrefs.AI_GROQ, JarvisPrefs.AI_OPENROUTER,
            JarvisPrefs.AI_CUSTOM
        };
        providerRow.removeAllViews();
        for (String p : providers) {
            boolean active = p.equals(selectedProvider);
            LinearLayout chip = JarvisUi.actionButton(
                this, 0, JarvisPrefs.getProviderLabel(p),
                active ? JarvisUi.BTN_PRIMARY : JarvisUi.BTN_TONAL,
                v -> {
                    if (p.equals(selectedProvider)) return;
                    JarvisPrefs.setProviderApiKey(this, selectedProvider, apiKeyEt.getText().toString());
                    JarvisPrefs.setProviderModel(this, selectedProvider, modelEt.getText().toString());
                    selectedProvider = p;
                    apiKeyEt.setText(JarvisPrefs.getProviderApiKey(this, selectedProvider));
                    modelEt.setText(JarvisPrefs.getProviderModel(this, selectedProvider));
                    refreshProviderUi();
                }
            );
            chip.setPadding(dp(14), 0, dp(14), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            lp.rightMargin = dp(8);
            providerRow.addView(chip, lp);
        }

        boolean isFree = JarvisPrefs.AI_FREE.equals(selectedProvider);
        boolean isCustom = JarvisPrefs.AI_CUSTOM.equals(selectedProvider);
        apiKeyLabelTv.setText(JarvisPrefs.getProviderLabel(selectedProvider) + " API Key");
        apiKeyHeaderRow.setVisibility(isFree ? View.GONE : View.VISIBLE);
        apiKeyEt.setVisibility(isFree ? View.GONE : View.VISIBLE);
        customUrlLabelTv.setVisibility(isCustom ? View.VISIBLE : View.GONE);
        customUrlEt.setVisibility(isCustom ? View.VISIBLE : View.GONE);

        modelPresetsRow.removeAllViews();
        for (String m : getPresetsForProvider(selectedProvider)) {
            LinearLayout mChip = JarvisUi.actionButton(this, 0, m, JarvisUi.BTN_TONAL, v -> modelEt.setText(m));
            mChip.setPadding(dp(12), 0, dp(12), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            lp.rightMargin = dp(6);
            modelPresetsRow.addView(mChip, lp);
        }
    }

    private String[] getPresetsForProvider(String p) {
        if (JarvisPrefs.AI_GEMINI.equals(p)) return new String[] {"gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-2.5-pro"};
        if (JarvisPrefs.AI_OPENAI.equals(p)) return new String[] {"gpt-4o-mini", "gpt-4o", "o3-mini"};
        if (JarvisPrefs.AI_CLAUDE.equals(p)) return new String[] {"claude-3-7-sonnet-latest", "claude-3-5-haiku-latest"};
        if (JarvisPrefs.AI_GROK.equals(p)) return new String[] {"grok-3-mini", "grok-3", "grok-2-vision-1212"};
        if (JarvisPrefs.AI_DEEPSEEK.equals(p)) return new String[] {"deepseek-chat", "deepseek-reasoner"};
        if (JarvisPrefs.AI_QWEN.equals(p)) return new String[] {"qwen-plus", "qwen-max", "qwen-turbo"};
        if (JarvisPrefs.AI_GROQ.equals(p)) return new String[] {"llama-3.3-70b-versatile", "deepseek-r1-distill-llama-70b"};
        if (JarvisPrefs.AI_OPENROUTER.equals(p)) return new String[] {"deepseek/deepseek-chat-v3-0324:free", "qwen/qwen3-235b-a22b:free", "meta-llama/llama-3.3-70b-instruct:free"};
        if (JarvisPrefs.AI_CUSTOM.equals(p)) return new String[] {"llama3.2", "qwen2.5", "deepseek-r1"};
        return new String[] {"openai", "deepseek", "qwen", "llama"};
    }

    private int voiceScore(Voice v) {
        int s = v.getQuality();
        if (v.isNetworkConnectionRequired()) s += 500;
        String c = v.getLocale().getCountry();
        if ("GB".equals(c) || "BD".equals(c)) s += 200;
        else if ("US".equals(c)) s += 150;
        return s;
    }

    private void refreshPrivilegeStatus() {
        new Thread(() -> {
            String mode = RootShell.getActivePrivilegeMode();
            boolean shizuku = AdbBridge.isShizukuInstalled(this);
            runOnUiThread(() -> {
                if (adbStatusTv == null) return;
                if (RootShell.PRIV_ROOT.equals(mode)) {
                    adbStatusTv.setText("● ACTIVE: ROOT (uid=0)" + (shizuku ? " • Shizuku detected" : ""));
                    adbStatusTv.setTextColor(JarvisUi.EMERALD);
                } else if (RootShell.PRIV_ADB.equals(mode)) {
                    adbStatusTv.setText("● ACTIVE: IN-APP ADB (uid=2000, port " + JarvisPrefs.getAdbPort(this) + ")");
                    adbStatusTv.setTextColor(JarvisUi.CYAN);
                } else {
                    adbStatusTv.setText("● LIMITED: NO ROOT / ADB NOT CONNECTED");
                    adbStatusTv.setTextColor(JarvisUi.AMBER);
                }
            });
        }).start();
    }

    private void persistAllPrefs() {
        if (apiKeyEt == null || execGroup == null) return;
        JarvisPrefs.setAiProvider(this, selectedProvider);
        JarvisPrefs.setProviderApiKey(this, selectedProvider, apiKeyEt.getText().toString());
        JarvisPrefs.setProviderModel(this, selectedProvider, modelEt.getText().toString());
        JarvisPrefs.setCustomBaseUrl(this, customUrlEt.getText().toString());
        JarvisPrefs.setAutoFallbackFree(this, fallbackToggle.isChecked());
        JarvisPrefs.setCallName(this, callNameEt.getText().toString());
        JarvisPrefs.setUnlockPin(this, pinEt.getText().toString());
        JarvisPrefs.setUnlockPassphrase(this, phraseEt.getText().toString());
        JarvisPrefs.setTtsVoice(this, voiceGroup.getSelectedKey());
        JarvisPrefs.setVoiceEngine(this, engineGroup.getSelectedKey());
        JarvisPrefs.setFreeTtsPitch(this, Float.parseFloat(pitchGroup.getSelectedKey()));

        JarvisPrefs.setExecMode(this, execGroup.getSelectedKey());
        RootShell.invalidatePrivilegeCache();

        JarvisPrefs.setVoiceLang(this, langGroup.getSelectedKey());
        JarvisPrefs.setWakeMode(this, wakeGroup.getSelectedKey());
        JarvisPrefs.setOrbDoubleTapAction(this, doubleTapGroup.getSelectedKey());

        JarvisPrefs.setVoiceReplyEnabled(this, voiceToggle.isChecked());
        JarvisPrefs.setSafetyShieldEnabled(this, shieldToggle.isChecked());
        JarvisPrefs.setOrbEnabled(this, orbToggle.isChecked());
        JarvisPrefs.setAndroDiveVisionEnabled(this, androVisionToggle.isChecked());
        JarvisPrefs.setAndroDiveConfirmGate(this, androGateToggle.isChecked());
        JarvisPrefs.setAndroDiveHudExclude(this, androHudExclToggle.isChecked());
        JarvisPrefs.setAndroDiveMcpEnabled(this, androMcpToggle.isChecked());
        if (androMcpToggle.isChecked()) AndroDiveMcpServer.start(this);
        else AndroDiveMcpServer.stop();
        JarvisPrefs.setDevAgentEnabled(this, devAgentToggle.isChecked());
        JarvisPrefs.setDevAutoApprove(this, devAutoApproveToggle.isChecked());
        JarvisPrefs.setDevWorkspace(this, devWsEt.getText().toString());
        JarvisPrefs.setSfxEnabled(this, sfxToggle.isChecked());
    }

    private void saveAndClose() {
        persistAllPrefs();
        if (orbToggle.isChecked() && !Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        }

        Intent svc = new Intent(this, JarvisService.class);
        svc.setAction(JarvisService.ACTION_UPDATE);
        startForegroundService(svc);

        Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        persistAllPrefs();
    }

    @Override
    protected void onDestroy() {
        if (galleryTts != null) {
            try { galleryTts.shutdown(); } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }

    private int dp(int v) {
        return JarvisUi.dp(this, v);
    }
}
