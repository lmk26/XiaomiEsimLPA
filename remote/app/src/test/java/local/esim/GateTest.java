package local.esim;

public final class GateTest {
    @org.junit.Test
    public void regression() {
        long owner = 5123456789L;
        assert Gate.authorized(owner, "private", owner, owner);
        assert !Gate.authorized(owner, "group", owner, owner);
        assert !Gate.authorized(owner, "private", owner, 55);
        assert !Gate.authorized(owner, "private", 55, owner);
        assert !Gate.authorized(0, "private", 0, 0);

        Gate gate = new Gate();
        gate.reset(100, -1);
        String menu = gate.button(7);
        assert !gate.confirming();
        assert !gate.consume(110, menu, 8);
        assert gate.consume(110, menu, 7);
        assert !gate.consume(110, menu, 7);
        gate.reset(120, 7);
        String confirm = gate.button(7);
        assert gate.confirming();
        assert !gate.consume(130, menu, 7);
        assert !gate.consume(130, gate.button(8), 8);
        assert gate.consume(130, confirm, 7);
        assert !gate.consume(140, confirm, 7);

        gate.reset(150, 7);
        assert !gate.consume(30150, gate.button(7), 7);
        gate.reset(200, -1);
        assert !gate.consume(180200, gate.button(7), 7);
        gate.reset(250, 7);
        String cancelled = gate.button(7);
        gate.reset(300, -1);
        assert !gate.consume(310, cancelled, 7);
        assert !new Gate().consume(310, cancelled, 7);
        System.out.println("GateTest OK");
    }
}
