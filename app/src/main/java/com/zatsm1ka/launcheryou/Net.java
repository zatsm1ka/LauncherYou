package com.zatsm1ka.launcheryou;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** The only place that uses the internet: the library of themes and the presets in Google Drive. Never on the main thread. */
final class Net {
    private Net() {}

    static final class Answer {
        int code;
        String text = "";
    }

    /** @param token for Google, null for everyone else; @param body null only asks; @param limit bytes that are read at most */
    static Answer ask(String way, String url, String token, String type, byte[] body, int limit) throws IOException {
        if (!url.startsWith("https://")) throw new IOException("not https");
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(12000);
            h.setReadTimeout(20000);
            h.setUseCaches(false);
            if (way.equals("PATCH")) {
                // Java does not know this word, Google takes it in a header
                h.setRequestMethod("POST");
                h.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            } else h.setRequestMethod(way);
            if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", type);
                h.setFixedLengthStreamingMode(body.length);
                h.getOutputStream().write(body);
            }
            Answer a = new Answer();
            a.code = h.getResponseCode();
            InputStream in = a.code < 400 ? h.getInputStream() : h.getErrorStream();
            if (in != null) a.text = read(in, limit);
            return a;
        } finally {
            h.disconnect();
        }
    }

    private static String read(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) {
            out.write(b, 0, n);
            if (out.size() > limit) throw new IOException("too large");
        }
        return new String(out.toByteArray(), "UTF-8");
    }
}
