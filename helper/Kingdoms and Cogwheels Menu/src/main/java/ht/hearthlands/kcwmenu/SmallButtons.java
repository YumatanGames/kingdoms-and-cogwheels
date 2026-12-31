package ht.hearthlands.kcwmenu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.widget.ModsButton;

/**
 * Many mods add a small square button to the main menu without looking where the others are.
 * Buttons that already stand neatly next to a big one stay; all others move to the nearest free place beside the big buttons.
 */
final class SmallButtons {
    private static final int SIZE = 20;
    private static final int GAP = 4;
    private static final int ROW = 24;

    static void tidy(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen screen)) {
            return;
        }
        AbstractWidget mods = null;
        List<AbstractWidget> all = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) {
                all.add(widget);
                if (widget instanceof ModsButton) {
                    mods = widget;
                }
            }
        }
        if (mods == null || mods.getWidth() < 150) {
            return;
        }
        int left = mods.getX();
        int right = mods.getX() + mods.getWidth();
        List<AbstractWidget> small = new ArrayList<>();
        int lowest = mods.getY();
        for (AbstractWidget widget : all) {
            boolean beside = widget.getX() + widget.getWidth() <= left || widget.getX() >= right;
            if (beside && widget.getWidth() <= SIZE && widget.getHeight() <= SIZE) {
                small.add(widget);
            } else if (!beside && widget.getHeight() == SIZE) {
                lowest = Math.max(lowest, widget.getY()); // the row with the settings
            }
        }
        // Our FancyMenu layout hides Realms, which leaves two big buttons above the mods; without FancyMenu there are three.
        int above = ModList.get().isLoaded("fancymenu") ? 2 : 3;
        List<int[]> places = new ArrayList<>();
        for (int column = 0; column < 3; column++) {
            for (int row = -above; row <= 1; row++) {
                int y = row == 1 ? lowest : mods.getY() + row * ROW;
                places.add(new int[] {right + GAP + column * ROW, y});
                places.add(new int[] {left - GAP - SIZE - column * ROW, y});
            }
        }
        List<AbstractWidget> homeless = new ArrayList<>();
        for (AbstractWidget widget : small) {
            if (!places.removeIf(place -> place[0] == widget.getX() && place[1] == widget.getY())) {
                homeless.add(widget);
            }
        }
        homeless.sort(Comparator.comparingInt(AbstractWidget::getY));
        for (AbstractWidget widget : homeless) {
            int x = widget.getX();
            int y = widget.getY();
            places.stream().min(Comparator.comparingInt(place -> 3 * Math.abs(place[0] - x) + Math.abs(place[1] - y))).ifPresent(place -> {
                widget.setPosition(place[0], place[1]);
                places.remove(place);
            });
        }
    }

    private SmallButtons() {}
}
