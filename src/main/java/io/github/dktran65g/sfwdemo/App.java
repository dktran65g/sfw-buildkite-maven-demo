package io.github.dktran65g.sfwdemo;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/** HTTP service with /health, /id and /stats?n=3,1,2. Listens on $PORT (default 8080). */
public final class App {
    private static final Logger LOG = Logger.getLogger(App.class.getName());
    private static final Gson GSON = new Gson();

    private App() {}

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/health", ex -> send(ex, 200, Map.of("status", "ok")));
        server.createContext("/id", ex -> send(ex, 200, Map.of("id", UUID.randomUUID().toString())));
        server.createContext("/stats", App::stats);
        server.start();
        LOG.info("listening on :" + port);
    }

    static String queryParam(String query, String name) {
        if (query == null) {
            return null;
        }
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            if (key.equals(name)) {
                return eq < 0 ? "" : java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static void stats(HttpExchange ex) throws IOException {
        try {
            send(ex, 200, Stats.of(queryParam(ex.getRequestURI().getRawQuery(), "n")));
        } catch (IllegalArgumentException e) {
            LOG.info("rejected /stats input: " + e.getMessage());
            send(ex, 400, Map.of("error", e.getMessage()));
        }
    }

    private static void send(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
