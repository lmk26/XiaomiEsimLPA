package local.esim;

final class Titles {
    static String display(String raw) {
        int end = raw.indexOf('\n');
        if (end < 0 || !raw.startsWith("t:", end + 1)) return raw;
        String name = raw.substring(0, end).trim();
        if (!name.isEmpty()) return name;
        String digits = raw.substring(end + 3).replaceAll("[^0-9]", "");
        return digits.length() >= 4 ? "eSIM •••• " + digits.substring(digits.length() - 4) : "eSIM";
    }
}
