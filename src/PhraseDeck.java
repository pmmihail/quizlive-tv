package ru.newyear.quiz.live;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * An offline, persistent shuffle bag. A card is consumed when shown, not when
 * answered, so leaving a game or restarting the process cannot repeat it.
 * A round never crosses the end of one cycle; the next game starts a fresh
 * shuffle only after every card in the previous one has been shown.
 */
final class PhraseDeck {
    private final List<String> all;
    private final Random random;
    private List<String> order;
    private int index;
    private int cycle;
    private String previous = "";

    PhraseDeck(List<String> ids, String snapshot, Random random) {
        if (ids.isEmpty() || new HashSet<>(ids).size() != ids.size()) {
            throw new IllegalArgumentException("Invalid phrase IDs");
        }
        this.all = new ArrayList<>(ids);
        this.random = random;
        if (!restore(snapshot)) {
            cycle = 0;
            shuffleNextCycle();
        }
    }

    private boolean restore(String snapshot) {
        if (snapshot == null || snapshot.isEmpty()) return false;
        try {
            String[] parts = snapshot.split("\\|", -1);
            if (parts.length != 5 || !parts[0].equals("1")) return false;
            int restoredCycle = Integer.parseInt(parts[1]);
            int restoredIndex = Integer.parseInt(parts[2]);
            List<String> restoredOrder = new ArrayList<>();
            Collections.addAll(restoredOrder, parts[4].split(",", -1));
            Set<String> valid = new HashSet<>(all);
            if (restoredCycle < 1 || restoredIndex < 0 || restoredIndex > all.size()
                    || restoredOrder.size() != all.size()
                    || !valid.equals(new HashSet<>(restoredOrder))) return false;
            // Last displayed ID (also retained over the exact cycle boundary).
            String restoredPrevious = parts[3];
            if (restoredIndex > 0 && !restoredPrevious.equals(restoredOrder.get(restoredIndex - 1))) {
                return false;
            }
            if (!restoredPrevious.isEmpty() && !valid.contains(restoredPrevious)) return false;
            cycle = restoredCycle;
            index = restoredIndex;
            previous = restoredPrevious;
            order = restoredOrder;
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void shuffleNextCycle() {
        order = new ArrayList<>(all);
        Collections.shuffle(order, random);
        if (order.size() > 1 && order.get(0).equals(previous)) {
            Collections.swap(order, 0, 1 + random.nextInt(order.size() - 1));
        }
        index = 0;
        cycle++;
    }

    int prepareGame(int requestedRounds) {
        if (requestedRounds < 1) throw new IllegalArgumentException("rounds must be positive");
        if (remaining() == 0) shuffleNextCycle();
        return Math.min(requestedRounds, remaining());
    }

    String draw() {
        if (remaining() == 0) throw new IllegalStateException("Start a new game after cycle end");
        previous = order.get(index++);
        return previous;
    }

    int remaining() { return order.size() - index; }
    int shown() { return index; }
    int size() { return order.size(); }
    int cycle() { return cycle; }

    String snapshot() {
        StringBuilder state = new StringBuilder("1|").append(cycle).append('|')
                .append(index).append('|').append(previous).append('|');
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) state.append(',');
            state.append(order.get(i));
        }
        return state.toString();
    }
}
