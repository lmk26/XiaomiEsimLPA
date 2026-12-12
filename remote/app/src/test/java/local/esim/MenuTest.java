package local.esim;

import java.util.*;

public final class MenuTest {
    @org.junit.Test
    public void regression() {
        Map<Integer, String> names = new LinkedHashMap<>();
        names.put(3, "#3 A");
        names.put(4, "#4 B +123456");
        Gate gate = new Gate();
        gate.reset(0, -1);
        for (boolean enabled : new boolean[]{true, false}) {
            Menu home = Menu.render("refresh", enabled, 3, names, gate);
            assert new ArrayList<>(home.buttons.values()).equals(Arrays.asList(
                    enabled ? "停用" : "启用", "获取列表", "切换", "刷新"));
            assert !home.text.contains("#4");
            Menu list = Menu.render("list", enabled, 3, names, gate);
            assert list.text.contains("#3") && list.text.contains("+123456");
            assert list.buttons.size() == 1 && "返回".equals(list.buttons.get("refresh"));
            Menu choices = Menu.render("switch", enabled, 3, names, gate);
            assert "返回".equals(choices.buttons.get("refresh"));
            assert !choices.buttons.containsKey(gate.button(3));
            assert choices.buttons.containsKey(gate.button(4)) == enabled;
        }
        names.remove(4);
        assert Menu.render("switch", true, 3, names, gate).buttons.size() == 1;
        System.out.println("MenuTest OK");
    }
}
