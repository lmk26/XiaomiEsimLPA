package local.esim;

public final class CredentialsTest {
    private static void reject(String text) {
        try {
            Credentials.token(text);
            throw new AssertionError();
        } catch (IllegalArgumentException expected) {
            assert !expected.getMessage().isEmpty();
        }
    }

    @org.junit.Test
    public void regression() {
        String sample = "1234567890:AbcDEF1234567890_xyz-4567890";
        assert Credentials.validOwner(Credentials.clean(" 5123456789\u200b"));
        assert !Credentials.validOwner("@name");
        assert !Credentials.validOwner("01");
        assert Credentials.token(sample).equals(sample);
        assert Credentials.token("BotFather\n" + sample + "\nKeep it safe.").equals(sample);
        assert Credentials.token("bot" + sample.replace(':', '：')).equals(sample);
        assert Credentials.token(" \u200b" + sample + "\n").equals(sample);
        reject("123:abc");
        reject("123456789012345678901");
        reject(sample + "\n" + sample);
        System.out.println("CredentialsTest OK");
    }
}
