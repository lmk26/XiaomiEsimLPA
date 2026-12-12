package local.esim;

final class Titles {
    static String display(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}\\uFFFD]+", " ")
                .replaceAll(" +", " ").trim();
    }

    private static String number(String value) {
        String compact = display(value).replaceAll("[ ()-]", "");
        return compact.matches("\\+?[0-9]{6,15}") ? compact : "";
    }

    static String telegram(String raw, String systemNumber, String carrier) {
        String title = display(raw);
        int tag = title.indexOf("t:");
        if (tag > 0 && title.charAt(tag - 1) != ' ') tag = -1;
        String name = tag < 0 ? title : title.substring(0, tag).trim();
        String phone = number(systemNumber);
        if (phone.isEmpty() && tag >= 0) phone = number(title.substring(title.lastIndexOf("t:") + 2));
        if (name.isEmpty()) name = display(carrier);
        if (name.isEmpty()) name = "eSIM";
        if (name.codePointCount(0, name.length()) > 24) name = name.substring(0, name.offsetByCodePoints(0, 23)) + "…";
        return phone.isEmpty() || name.contains(phone) ? name : name + " " + phone;
    }
}
