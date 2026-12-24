package ua.shepit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.loading.FMLPaths;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

/** Відповіді від нейромережі. Якщо вона недоступна, гравець відповідає заготовкою. */
final class AiChat {
    private static final List<String[]> HISTORY = new ArrayList<>();
    private static boolean busy, warned;

    static void clear() { HISTORY.clear(); warned = false; }

    private static Properties config() {
        Properties c = new Properties();
        c.setProperty("url", "http://127.0.0.1:11434/v1/chat/completions");
        c.setProperty("model", "gemma3:4b");
        c.setProperty("key", "");
        Path file = FMLPaths.CONFIGDIR.get().resolve("shepit-ai.properties");
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) { c.load(r); }
            } else {
                try (var w = Files.newBufferedWriter(file)) { c.store(w, "Shepit AI"); }
            }
        } catch (Exception ignored) {
        }
        return c;
    }

    private static JsonObject message(String role, String text) {
        JsonObject o = new JsonObject();
        o.addProperty("role", role);
        o.addProperty("content", text);
        return o;
    }

    static void reply(MinecraftServer server, String text, boolean creepy, String backup) {
        if (busy) return;
        busy = true;
        Properties c = config();
        JsonArray messages = new JsonArray();
        messages.add(message("system", "Ти граєш персонажа Sashko_07 у хоррор-грі в Minecraft. "
                + "Відповідай тільки українською, одним коротким реченням, як у чаті гри, з малої літери. "
                + (creepy ? "Ти вже не людина: говори спокійно, дивно і тривожно, натякай, що стежиш за гравцем у грі. "
                        : "Ти привітний гравець, який хоче подружитися, але інколи кажеш щось трохи дивне. ")
                + "Ніколи не кажи про реальні загрози, насильство чи самоушкодження і не питай особисті дані. "
                + "Якщо гравцеві справді погано або він просить припинити, вийди з ролі й скажи, що це лише гра."));
        for (String[] h : HISTORY) messages.add(message(h[0], h[1]));
        messages.add(message("user", text));
        JsonObject body = new JsonObject();
        body.addProperty("model", c.getProperty("model"));
        body.addProperty("max_tokens", 80);
        body.add("messages", messages);

        CompletableFuture.supplyAsync(() -> {
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(c.getProperty("url")).openConnection();
                h.setRequestMethod("POST");
                h.setConnectTimeout(3000);
                h.setReadTimeout(60000);
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json");
                if (!c.getProperty("key").isBlank())
                    h.setRequestProperty("Authorization", "Bearer " + c.getProperty("key"));
                try (var out = h.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                try (var in = new InputStreamReader(h.getInputStream(), StandardCharsets.UTF_8)) {
                    String a = JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("choices").get(0)
                            .getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
                    a = a.replaceAll("\\s+", " ").trim();
                    return a.length() > 200 ? a.substring(0, 200) : a;
                }
            } catch (Exception ex) {
                return null;
            }
        }).thenAccept(answer -> server.execute(() -> {
            busy = false;
            if (answer == null || answer.isEmpty()) {
                if (!warned) {
                    warned = true;
                    server.getPlayerList().broadcastSystemMessage(
                            Component.literal("[Шепіт] ШІ недоступний, відповіді прості. Перевір Ollama."), false);
                }
                Director.say(backup, 30);
                return;
            }
            HISTORY.add(new String[]{"user", text});
            HISTORY.add(new String[]{"assistant", answer});
            while (HISTORY.size() > 10) HISTORY.remove(0);
            Director.say(answer, 10);
        }));
    }
}
