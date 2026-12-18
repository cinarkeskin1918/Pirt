package com.jarvis.ai;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rich Native Markdown & Syntax-Highlighted Code Block Renderer.
 */
public final class MarkdownRenderer {

    public interface RunShellCallback {
        void onRunShell(String cmd);
    }

    private static final Pattern CODE_FENCE = Pattern.compile("```([a-zA-Z0-9_-]*)\\s*\\n([\\s\\S]*?)```");

    public static void render(Context ctx, LinearLayout container, String markdown, RunShellCallback runCb) {
        if (markdown == null) return;
        Matcher m = CODE_FENCE.matcher(markdown);
        int last = 0;
        while (m.find()) {
            String prose = markdown.substring(last, m.start()).trim();
            if (!prose.isEmpty()) addProseBlock(ctx, container, prose);

            String lang = m.group(1) != null ? m.group(1).trim() : "";
            String code = m.group(2) != null ? m.group(2).trim() : "";
            addCodeCard(ctx, container, lang, code, runCb);
            last = m.end();
        }
        String tail = markdown.substring(last).trim();
        if (!tail.isEmpty()) addProseBlock(ctx, container, tail);
    }

    private static void addProseBlock(Context ctx, LinearLayout container, String text) {
        String[] lines = text.split("\n");
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (i > 0) ssb.append("\n");
            if (line.startsWith("### ")) {
                appendStyledHeading(ctx, ssb, line.substring(4), JarvisUi.SKY);
            } else if (line.startsWith("## ")) {
                appendStyledHeading(ctx, ssb, line.substring(3), JarvisUi.CYAN);
            } else if (line.startsWith("# ")) {
                appendStyledHeading(ctx, ssb, line.substring(2), JarvisUi.TEXT_PRI);
            } else if (line.startsWith("- ") || line.startsWith("* ")) {
                ssb.append("• ");
                appendInlineFormatting(ssb, line.substring(2));
            } else {
                appendInlineFormatting(ssb, line);
            }
        }
        TextView tv = new TextView(ctx);
        tv.setText(ssb);
        tv.setTextColor(JarvisUi.TEXT_PRI);
        tv.setTextSize(13.5f);
        tv.setTypeface(JarvisUi.fontMedium(ctx));
        tv.setLineSpacing(3f, 1.20f);
        tv.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = JarvisUi.dp(ctx, 4);
        container.addView(tv, lp);
    }

    private static void appendStyledHeading(Context ctx, SpannableStringBuilder ssb, String text, int color) {
        int start = ssb.length();
        ssb.append(text);
        ssb.setSpan(new StyleSpan(Typeface.BOLD), start, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ssb.setSpan(new ForegroundColorSpan(color), start, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void appendInlineFormatting(SpannableStringBuilder ssb, String line) {
        int idx = 0;
        while (idx < line.length()) {
            if (line.startsWith("**", idx)) {
                int end = line.indexOf("**", idx + 2);
                if (end > idx + 2) {
                    int s = ssb.length();
                    ssb.append(line.substring(idx + 2, end));
                    ssb.setSpan(new StyleSpan(Typeface.BOLD), s, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    idx = end + 2;
                    continue;
                }
            }
            if (line.charAt(idx) == '`') {
                int end = line.indexOf('`', idx + 1);
                if (end > idx + 1) {
                    int s = ssb.length();
                    ssb.append(" ").append(line.substring(idx + 1, end)).append(" ");
                    ssb.setSpan(new TypefaceSpan("monospace"), s, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ssb.setSpan(new BackgroundColorSpan(Color.parseColor("#18243E")), s, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ssb.setSpan(new ForegroundColorSpan(JarvisUi.CYAN), s, ssb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    idx = end + 1;
                    continue;
                }
            }
            ssb.append(line.charAt(idx));
            idx++;
        }
    }

    private static void addCodeCard(Context ctx, LinearLayout container, String lang, String code, RunShellCallback runCb) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(JarvisUi.cardBg(ctx, Color.parseColor("#060A14"), JarvisUi.HAIRLINE, 12));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cLp.topMargin = JarvisUi.dp(ctx, 8);
        cLp.bottomMargin = JarvisUi.dp(ctx, 4);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackgroundColor(Color.parseColor("#0D1526"));
        hdr.setPadding(JarvisUi.dp(ctx, 10), JarvisUi.dp(ctx, 6), JarvisUi.dp(ctx, 8), JarvisUi.dp(ctx, 6));

        TextView lTv = new TextView(ctx);
        lTv.setText(lang.isEmpty() ? "code" : lang.toLowerCase());
        lTv.setTextColor(JarvisUi.TEXT_SEC);
        lTv.setTextSize(10.5f);
        lTv.setTypeface(JarvisUi.fontMono(ctx));
        hdr.addView(lTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean isShell = "sh".equalsIgnoreCase(lang) || "bash".equalsIgnoreCase(lang) || "shell".equalsIgnoreCase(lang);
        if (isShell && runCb != null) {
            TextView runBtn = new TextView(ctx);
            runBtn.setText("Run ▶");
            runBtn.setTextColor(JarvisUi.EMERALD);
            runBtn.setTextSize(10.5f);
            runBtn.setTypeface(JarvisUi.fontSemiBold(ctx));
            runBtn.setPadding(JarvisUi.dp(ctx, 8), JarvisUi.dp(ctx, 3), JarvisUi.dp(ctx, 8), JarvisUi.dp(ctx, 3));
            runBtn.setOnClickListener(v -> {
                JarvisUi.haptic(v);
                runCb.onRunShell(code);
            });
            hdr.addView(runBtn);
        }

        TextView copyBtn = new TextView(ctx);
        copyBtn.setText("Copy");
        copyBtn.setTextColor(JarvisUi.SKY);
        copyBtn.setTextSize(10.5f);
        copyBtn.setTypeface(JarvisUi.fontSemiBold(ctx));
        copyBtn.setPadding(JarvisUi.dp(ctx, 8), JarvisUi.dp(ctx, 3), JarvisUi.dp(ctx, 4), JarvisUi.dp(ctx, 3));
        copyBtn.setOnClickListener(v -> {
            JarvisUi.haptic(v);
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("code", code));
                Toast.makeText(ctx, "Code copied", Toast.LENGTH_SHORT).show();
            }
        });
        hdr.addView(copyBtn);
        card.addView(hdr);

        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        TextView codeTv = new TextView(ctx);
        codeTv.setText(code);
        codeTv.setTextColor(Color.parseColor("#E2E8F0"));
        codeTv.setTextSize(11.5f);
        codeTv.setTypeface(JarvisUi.fontMono(ctx));
        codeTv.setPadding(JarvisUi.dp(ctx, 12), JarvisUi.dp(ctx, 10), JarvisUi.dp(ctx, 12), JarvisUi.dp(ctx, 10));
        codeTv.setTextIsSelectable(true);
        hsv.addView(codeTv);
        card.addView(hsv);

        container.addView(card, cLp);
    }
}
