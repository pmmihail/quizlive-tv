package ru.newyear.quiz.live;

import android.content.Context;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Fixed, bundled text-only questions; no network or audio required. */
final class PhraseCatalog {
    final String id;
    final String category;
    final String source;
    final String start;
    final String end;

    private PhraseCatalog(JSONObject row) throws Exception {
        id = row.getString("id");
        category = row.getString("category");
        source = row.getString("source");
        start = row.getString("start");
        end = row.getString("end");
        if (!id.matches("[0-9a-f]{16}") || category.trim().isEmpty() ||
                source.trim().isEmpty() || start.trim().isEmpty() || end.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid phrase card");
        }
    }

    static Map<String, PhraseCatalog> load(Context context) {
        Map<String, PhraseCatalog> result = new LinkedHashMap<>();
        try (InputStream input = context.getAssets().open("phrases.json");
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] bytes = new byte[8192];
            int count;
            while ((count = input.read(bytes)) != -1) buffer.write(bytes, 0, count);
            JSONArray array = new JSONArray(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < array.length(); i++) {
                PhraseCatalog phrase = new PhraseCatalog(array.getJSONObject(i));
                if (result.put(phrase.id, phrase) != null) {
                    throw new IllegalArgumentException("Duplicate phrase ID");
                }
            }
        } catch (Exception e) {
            Log.e("XmasQuiz", "Failed to load phrases", e);
            result.clear();
        }
        return result;
    }
}
