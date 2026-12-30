package ru.newyear.quiz.live;

import android.content.SharedPreferences;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

final class PhraseGame {
    private final Map<String, PhraseCatalog> cards;
    private final SharedPreferences preferences;
    private final Random random = new Random();
    private PhraseDeck deck;
    PhraseCatalog current;
    int round, total, guessed, missed;
    boolean hint;
    String phase = "intro", error = "";

    PhraseGame(Map<String, PhraseCatalog> cards, SharedPreferences preferences) {
        this.cards = cards;
        this.preferences = preferences;
        if (!cards.isEmpty()) restore(preferences.getString("phrase_deck_v1", ""));
    }

    private void restore(String snapshot) {
        deck = new PhraseDeck(new ArrayList<>(cards.keySet()), snapshot, random);
    }

    private void draw() {
        String before = deck.snapshot();
        String id = deck.draw();
        if (!preferences.edit().putString("phrase_deck_v1", deck.snapshot()).commit()) {
            restore(before);
            error = "Не удалось сохранить очередь. Повторите действие.";
            return;
        }
        error = "";
        current = cards.get(id);
        round++;
        hint = false;
        phase = "question";
    }

    void command(String action, int rounds) {
        if (deck == null) return;
        if (action.equals("start") && (phase.equals("intro") || phase.equals("summary"))
                && rounds >= 5 && rounds <= 30) {
            total = deck.prepareGame(rounds);
            round = guessed = missed = 0;
            draw();
        } else if (action.equals("hint") && phase.equals("question")) {
            hint = true;
        } else if ((action.equals("miss") || action.equals("guess")) && phase.equals("question")) {
            if (action.equals("guess")) guessed++; else missed++;
            phase = "answer";
        } else if (action.equals("next") && phase.equals("answer")) {
            if (round == total) phase = "summary"; else draw();
        } else if (action.equals("reset")) {
            current = null;
            round = total = guessed = missed = 0;
            hint = false;
            phase = "intro";
            error = "";
        }
    }

    JSONObject state() throws JSONException {
        JSONObject state = new JSONObject().put("phase", phase).put("round", round)
                .put("total", total).put("guessed", guessed).put("missed", missed)
                .put("hint", hint).put("error", error).put("size", cards.size())
                .put("cycle", deck == null ? 0 : deck.cycle())
                .put("shown", deck == null ? 0 : deck.shown());
        if (current != null) {
            state.put("start", current.start).put("end", current.end)
                    .put("source", current.source).put("category", current.category);
        }
        return state;
    }
}
