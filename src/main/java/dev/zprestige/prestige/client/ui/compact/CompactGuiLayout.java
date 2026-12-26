package dev.zprestige.prestige.client.ui.compact;

/** Compact panels wrap into rows rather than placing categories offscreen. */
public final class CompactGuiLayout {
    public record Bounds(int x, int y, int width, int maxHeight) {}
    private CompactGuiLayout() {}
    public static Bounds[] arrange(int width, int height, int count) {
        int panelWidth = Math.max(40, Math.min(142, width - 12));
        int columns = Math.max(1, Math.min(count, (width - 6) / (panelWidth + 6)));
        int rows = Math.max(1, (count + columns - 1) / columns);
        int rowHeight = Math.max(36, (height - 24) / rows);
        Bounds[] result = new Bounds[count];
        for (int i = 0; i < count; i++)
            result[i] = new Bounds(6 + i % columns * (panelWidth + 6), 6 + i / columns * rowHeight, panelWidth, rowHeight - 20);
        return result;
    }
}
