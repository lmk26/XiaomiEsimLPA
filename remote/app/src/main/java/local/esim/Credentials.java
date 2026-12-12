package local.esim;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Credentials {
    private static final Pattern TOKEN = Pattern.compile(
            "(?<![A-Za-z0-9_-])(?:bot)?([1-9][0-9]{0,15}:[A-Za-z0-9_-]+)(?![A-Za-z0-9_-])");

    static String clean(String input) {
        return input.replaceAll("[\\p{Cf}\\p{Z}\\s]+$", "").replaceAll("^[\\p{Cf}\\p{Z}\\s]+", "");
    }

    static boolean validOwner(String value) {
        return value.matches("[1-9][0-9]{0,15}");
    }

    static String token(String input) {
        String value = clean(input).replace('：', ':').replaceAll("\\p{Cf}", "");
        Matcher match = TOKEN.matcher(value);
        if (!match.find()) throw new IllegalArgumentException(
                "请从 @BotFather 复制完整 Token，包含开头的数字、冒号和后面的密钥");
        String token = match.group(1);
        if (match.find()) throw new IllegalArgumentException("发现多个 Token，请只粘贴一个");
        if (token.length() - token.indexOf(':') - 1 < 20)
            throw new IllegalArgumentException("冒号后的密钥过短，请重新复制完整 Token");
        return token;
    }
}
