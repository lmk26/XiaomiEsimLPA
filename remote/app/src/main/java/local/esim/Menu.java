package local.esim;

import java.util.LinkedHashMap;
import java.util.Map;

final class Menu {
    final Map<String, String> buttons = new LinkedHashMap<>();
    final String text;

    Menu(String text) { this.text = text; }

    Menu back(String page) {
        buttons.put(page, "返回");
        return this;
    }

    static Menu render(String page, boolean enabled, int current, Map<Integer, String> names, Gate gate) {
        String status = "卡槽 2 · " + (enabled ? "已启用" : "已停用") + "\n当前配置 " + names.get(current);
        if ("list".equals(page)) {
            StringBuilder list = new StringBuilder("eSIM 列表 · " + names.size() + " 个配置");
            for (int id : names.keySet()) {
                list.append("\n\n").append(names.get(id));
                if (id == current) list.append(enabled ? "（已启用）" : "（当前，已停用）");
            }
            return new Menu(list.toString()).back("refresh");
        }
        if ("switch".equals(page)) {
            if (!enabled) return new Menu(status + "\n请先返回首页启用卡槽 2。").back("refresh");
            if (names.size() == 1) return new Menu(status + "\n没有其他可切换的配置。").back("refresh");
            Menu choices = new Menu(status + "\n请选择要切换的 eSIM。");
            for (int id : names.keySet()) {
                if (id != current) choices.buttons.put(gate.button(id), names.get(id));
            }
            return choices.back("refresh");
        }
        Menu home = new Menu(status);
        home.buttons.put(gate.button(current), enabled ? "停用" : "启用");
        home.buttons.put("list", "获取列表");
        home.buttons.put("switch", "切换");
        home.buttons.put("refresh", "刷新");
        return home;
    }
}
