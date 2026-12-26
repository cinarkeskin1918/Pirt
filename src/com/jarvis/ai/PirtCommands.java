package com.jarvis.ai;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.util.Locale;

public class PirtCommands {
    public static String tryCommand(Context ctx, String rawText) {
        if (rawText == null) return null;
        String t = rawText.toLowerCase(new Locale("tr", "TR")).trim();

        if (t.contains("whatsapp") || t.contains("vatsap")) {
            if (t.contains("mesaj")) {
                String msg = "";
                int i = t.indexOf(":");
                if (i >= 0) msg = rawText.substring(i + 1).trim();
                else if (t.contains("yaz")) msg = rawText.substring(t.indexOf("yaz") + 3).trim();
                if (msg.isEmpty()) return "Mesajı şöyle söyle pırtım: WhatsApp'ta mesaj yaz: selam";
                try {
                    Intent in = new Intent(Intent.ACTION_SEND);
                    in.setType("text/plain");
                    in.setPackage("com.whatsapp");
                    in.putExtra(Intent.EXTRA_TEXT, msg);
                    in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(in);
                    return "WhatsApp'ta mesajı yazdım, kişiyi seçip gönder tuşuna sen bas.";
                } catch (Exception e) { return "WhatsApp açılamadı pırtım."; }
            }
            return openApp(ctx, "com.whatsapp", "WhatsApp");
        }

        if (t.contains("youtube") && (t.contains("aç") || t.contains("izle") || t.contains("ara"))) {
            String q = t.replace("youtube'da", "").replace("youtube", "")
                .replace("videosunu", "").replace("video", "")
                .replace("aç", "").replace("izle", "").replace("ara", "").trim();
            if (q.isEmpty()) return openApp(ctx, "com.google.android.youtube", "YouTube");
            try {
                Intent in = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)));
                in.setPackage("com.google.android.youtube");
                in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(in);
                return "YouTube'da " + q + " açıyorum.";
            } catch (Exception e) { return "YouTube açılamadı pırtım."; }
        }

        if (t.contains("aç")) {
            if (t.contains("roblox")) return openApp(ctx, "com.roblox.client", "Roblox");
            if (t.contains("chrome")) return openApp(ctx, "com.android.chrome", "Chrome");
            if (t.contains("kamera")) return openApp(ctx, "com.sec.android.app.camera", "Kamera");
            if (t.contains("ayarlar")) return openApp(ctx, "com.android.settings", "Ayarlar");
            if (t.contains("galeri")) return openApp(ctx, "com.sec.android.gallery3d", "Galeri");
            if (t.contains("spotify")) return openApp(ctx, "com.spotify.music", "Spotify");
            if (t.contains("minecraft")) return openApp(ctx, "com.mojang.minecraftpe", "Minecraft");
        }
        return null;
    }

    private static String openApp(Context ctx, String pkg, String name) {
        try {
            Intent in = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (in == null) return name + " tablette yok galiba pırtım.";
            in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(in);
            return name + " açılıyor.";
        } catch (Exception e) { return name + " açılamadı pırtım."; }
    }
}
