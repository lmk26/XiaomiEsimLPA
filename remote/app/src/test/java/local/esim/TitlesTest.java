package local.esim;

public final class TitlesTest {
    @org.junit.Test
    public void regression() {
        assert Titles.display("A\r\nB\nC\u2028D").equals("A B C D");
        assert Titles.display("giffgaff\u0011").equals("giffgaff");
        assert Titles.display("A\nt:+123456").equals("A t:+123456");
        assert Titles.telegram("A\nt:A t:+123456", "", "").equals("A +123456");
        assert Titles.telegram("\nt:+123456", null, "B").equals("B +123456");
        assert Titles.telegram("C\nt:+123456", "+999999", "").equals("C +999999");
        assert Titles.telegram("D\nt:abc1", "", "").equals("D");
        System.out.println("TitlesTest OK");
    }
}
