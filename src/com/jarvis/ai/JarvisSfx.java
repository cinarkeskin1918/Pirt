package com.jarvis.ai;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;

/**
 * Lightweight sci-fi HUD sound effects engine using pre-generated WAV assets.
 */
public final class JarvisSfx {

    private static SoundPool pool;
    private static int idWake, idSend, idDone, idAlert;
    private static boolean initialized = false;

    public static synchronized void init(Context ctx) {
        if (initialized || ctx == null) return;
        try {
            AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            pool = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(aa).build();
            idWake = load(ctx, "sfx/wake.wav");
            idSend = load(ctx, "sfx/send.wav");
            idDone = load(ctx, "sfx/done.wav");
            idAlert = load(ctx, "sfx/alert.wav");
            initialized = true;
        } catch (Throwable ignored) {}
    }

    private static int load(Context ctx, String path) {
        try {
            AssetFileDescriptor afd = ctx.getAssets().openFd(path);
            int id = pool.load(afd, 1);
            afd.close();
            return id;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void playWake(Context ctx) { play(ctx, idWake); }
    public static void playSend(Context ctx) { play(ctx, idSend); }
    public static void playDone(Context ctx) { play(ctx, idDone); }
    public static void playAlert(Context ctx) { play(ctx, idAlert); }

    private static void play(Context ctx, int soundId) {
        if (ctx == null || !JarvisPrefs.isSfxEnabled(ctx)) return;
        init(ctx.getApplicationContext());
        if (pool != null && soundId > 0) {
            try { pool.play(soundId, 0.7f, 0.7f, 1, 0, 1.0f); } catch (Throwable ignored) {}
        }
    }
}
