package local.esim;

import java.util.UUID;

final class Gate {
    private String prefix;
    private long until;
    private int target = -1;

    static boolean authorized(long owner, String type, long chat, long sender) {
        return owner > 0 && "private".equals(type) && chat == owner && sender == owner;
    }

    void reset(long now, int id) {
        prefix = UUID.randomUUID() + "/";
        until = now + (id < 0 ? 180000 : 30000);
        target = id;
    }

    String button(int id) { return prefix + id; }

    boolean consume(long now, String data, int id) {
        if (prefix == null || now >= until || id < 0 || !button(id).equals(data) ||
                (target >= 0 && target != id)) return false;
        prefix = null;
        return true;
    }

    boolean confirming() { return target >= 0; }
}
