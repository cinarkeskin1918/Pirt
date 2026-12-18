package com.jarvis.ai;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Multi-Session Chat Persistence Store for J.A.R.V.I.S. AI.
 */
public final class ChatSessionStore {

    private static final String PREF = "jarvis_chat_sessions";
    private static final String KEY_LIST = "sessions_json";

    public static final class SessionSummary {
        public final String id;
        public final String title;
        public final long updatedAt;
        public final int count;

        public SessionSummary(String id, String title, long updatedAt, int count) {
            this.id = id;
            this.title = title;
            this.updatedAt = updatedAt;
            this.count = count;
        }
    }

    public static final class ChatMsg {
        public final String tag;
        public final String text;
        public final String hexColor;

        public ChatMsg(String tag, String text, String hexColor) {
            this.tag = tag;
            this.text = text;
            this.hexColor = hexColor;
        }
    }

    private static JSONArray loadAll(Context ctx) {
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        try {
            return new JSONArray(sp.getString(KEY_LIST, "[]"));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    private static void saveAll(Context ctx, JSONArray arr) {
        ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_LIST, arr.toString()).apply();
    }

    public static String createSessionId() {
        return "s_" + System.currentTimeMillis();
    }

    public static synchronized void appendMessage(Context ctx, String sessionId, String tag, String text, String hexColor) {
        if (ctx == null || sessionId == null) return;
        JSONArray all = loadAll(ctx);
        JSONObject target = null;
        int idx = -1;
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && sessionId.equals(o.optString("id"))) {
                target = o;
                idx = i;
                break;
            }
        }
        try {
            if (target == null) {
                target = new JSONObject();
                target.put("id", sessionId);
                target.put("title", "New Conversation");
                target.put("messages", new JSONArray());
            } else {
                all.remove(idx);
            }
            JSONArray msgs = target.optJSONArray("messages");
            if (msgs == null) msgs = new JSONArray();
            if ("YOU".equals(tag) && "New Conversation".equals(target.optString("title"))) {
                String clean = text.replace("\n", " ").trim();
                target.put("title", clean.length() > 38 ? clean.substring(0, 38) + "..." : clean);
            }
            msgs.put(new JSONObject().put("tag", tag).put("text", text).put("color", hexColor));
            while (msgs.length() > 60) msgs.remove(0);
            target.put("messages", msgs);
            target.put("updatedAt", System.currentTimeMillis());

            JSONArray next = new JSONArray();
            next.put(target);
            for (int i = 0; i < Math.min(25, all.length()); i++) {
                next.put(all.get(i));
            }
            saveAll(ctx, next);
        } catch (Throwable ignored) {}
    }

    public static List<SessionSummary> listSessions(Context ctx) {
        List<SessionSummary> out = new ArrayList<>();
        JSONArray all = loadAll(ctx);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            JSONArray msgs = o.optJSONArray("messages");
            out.add(new SessionSummary(
                o.optString("id"),
                o.optString("title", "Conversation"),
                o.optLong("updatedAt", 0),
                msgs != null ? msgs.length() : 0
            ));
        }
        return out;
    }

    public static List<ChatMsg> loadMessages(Context ctx, String sessionId) {
        List<ChatMsg> out = new ArrayList<>();
        JSONArray all = loadAll(ctx);
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && sessionId.equals(o.optString("id"))) {
                JSONArray msgs = o.optJSONArray("messages");
                if (msgs != null) {
                    for (int j = 0; j < msgs.length(); j++) {
                        JSONObject m = msgs.optJSONObject(j);
                        if (m != null) {
                            out.add(new ChatMsg(m.optString("tag"), m.optString("text"), m.optString("color", "#00F0FF")));
                        }
                    }
                }
                break;
            }
        }
        return out;
    }

    public static synchronized void deleteSession(Context ctx, String sessionId) {
        JSONArray all = loadAll(ctx);
        JSONArray next = new JSONArray();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.optJSONObject(i);
            if (o != null && !sessionId.equals(o.optString("id"))) {
                next.put(o);
            }
        }
        saveAll(ctx, next);
    }
}
