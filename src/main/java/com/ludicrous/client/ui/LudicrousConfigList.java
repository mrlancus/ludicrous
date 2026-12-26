package com.ludicrous.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Scrollable native Minecraft 26.2 option list supporting section banners, diagnostic status cards,
 * and rich option rows (label + live status badge + description + interactive control).
 */
public final class LudicrousConfigList extends ContainerObjectSelectionList<LudicrousConfigList.Entry> {
    private static final int ROW_HEIGHT = 34;

    public LudicrousConfigList(Minecraft minecraft, int width, int height, int y) {
        super(minecraft, width, height, y, ROW_HEIGHT);
    }

    @Override
    public int getRowWidth() {
        return Math.min(440, this.width - 36);
    }

    @Override
    protected int scrollBarX() {
        return this.getRowRight() + 8;
    }

    public void clearAllEntries() {
        this.clearEntries();
    }

    public void addSectionHeader(String title, String subtitle) {
        this.addEntry(new SectionHeaderEntry(title, subtitle));
    }

    public void addInfoCard(String label, String detail, String badgeText, int badgeColor) {
        this.addEntry(new InfoRowEntry(label, detail, badgeText, badgeColor));
    }

    public void addOptionRow(
        String label,
        String description,
        String badgeText,
        int badgeColor,
        AbstractWidget control
    ) {
        this.addEntry(new OptionRowEntry(label, description, badgeText, badgeColor, control));
    }

    public abstract static class Entry extends ContainerObjectSelectionList.Entry<Entry> {
    }

    private static final class SectionHeaderEntry extends Entry {
        private final String title;
        private final String subtitle;

        SectionHeaderEntry(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x = getContentX();
            int y = getContentY();
            int w = getContentWidth();

            graphics.fill(x, y + 3, x + w, y + getContentHeight() - 2, 0x66162432);
            graphics.fill(x, y + 3, x + 3, y + getContentHeight() - 2, 0xFF34D8C5);
            graphics.text(font, title, x + 9, y + 6, 0xFF66F2E0);
            if (subtitle != null && !subtitle.isEmpty()) {
                graphics.text(font, trimToWidth(font, subtitle, w - 16), x + 9, y + 18, 0xFFAAB8C5);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private static final class InfoRowEntry extends Entry {
        private final String label;
        private final String detail;
        private final String badgeText;
        private final int badgeColor;

        InfoRowEntry(String label, String detail, String badgeText, int badgeColor) {
            this.label = label;
            this.detail = detail;
            this.badgeText = badgeText;
            this.badgeColor = badgeColor;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x = getContentX();
            int y = getContentY();
            int w = getContentWidth();
            int h = getContentHeight();

            graphics.fill(x, y + 1, x + w, y + h - 1, hovered ? 0x5522303F : 0x44151E28);
            graphics.outline(x, y + 1, w, h - 2, 0x443A5068);

            int rightPadding = 8;
            if (badgeText != null && !badgeText.isEmpty()) {
                int badgeW = font.width(badgeText) + 10;
                int bx = x + w - badgeW - 6;
                int by = y + (h - 14) / 2;
                graphics.fill(bx, by, bx + badgeW, by + 14, 0xAA0E151D);
                graphics.outline(bx, by, badgeW, 14, badgeColor);
                graphics.text(font, badgeText, bx + 5, by + 3, badgeColor);
                rightPadding = badgeW + 14;
            }

            int maxTextWidth = Math.max(80, w - rightPadding - 10);
            graphics.text(font, trimToWidth(font, label, maxTextWidth), x + 8, y + 5, 0xFFF2F6FA);
            if (detail != null && !detail.isEmpty()) {
                graphics.text(font, trimToWidth(font, detail, maxTextWidth), x + 8, y + 17, 0xFF9FB0C2);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private static final class OptionRowEntry extends Entry {
        private final String label;
        private final String description;
        private final String badgeText;
        private final int badgeColor;
        private final AbstractWidget control;
        private final List<AbstractWidget> childrenList;

        OptionRowEntry(
            String label,
            String description,
            String badgeText,
            int badgeColor,
            AbstractWidget control
        ) {
            this.label = label;
            this.description = description;
            this.badgeText = badgeText;
            this.badgeColor = badgeColor;
            this.control = control;
            this.childrenList = List.of(control);
        }

        private int syncControlPosition() {
            int x = getContentX();
            int y = getContentY();
            int w = getContentWidth();
            int h = getContentHeight();
            int controlX = x + w - control.getWidth() - 6;
            int controlY = y + (h - control.getHeight()) / 2;
            control.setPosition(controlX, controlY);
            return controlX;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x = getContentX();
            int y = getContentY();
            int w = getContentWidth();
            int h = getContentHeight();

            graphics.fill(x, y + 1, x + w, y + h - 1, hovered ? 0x66223142 : 0x44141C25);
            graphics.outline(x, y + 1, w, h - 2, hovered ? 0x8838C8B8 : 0x3335485C);

            int controlX = syncControlPosition();
            control.extractRenderState(graphics, mouseX, mouseY, partialTick);

            int textMaxW = Math.max(80, controlX - x - 14);
            int labelX = x + 8;
            int labelY = y + 5;

            if (badgeText != null && !badgeText.isEmpty()) {
                int badgeW = font.width(badgeText) + 8;
                int titleMaxW = Math.max(50, textMaxW - badgeW - 6);
                String trimmedTitle = trimToWidth(font, label, titleMaxW);
                graphics.text(font, trimmedTitle, labelX, labelY, 0xFFF5F8FC);

                int bx = labelX + font.width(trimmedTitle) + 6;
                graphics.fill(bx, labelY - 1, bx + badgeW, labelY + 10, 0xBB0C1219);
                graphics.outline(bx, labelY - 1, badgeW, 11, badgeColor);
                graphics.text(font, badgeText, bx + 4, labelY + 1, badgeColor);
            } else {
                graphics.text(font, trimToWidth(font, label, textMaxW), labelX, labelY, 0xFFF5F8FC);
            }

            if (description != null && !description.isEmpty()) {
                graphics.text(font, trimToWidth(font, description, textMaxW), labelX, y + 18, 0xFF9FB0C2);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            if (getContentWidth() > 0) {
                syncControlPosition();
            }
            return childrenList;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return childrenList;
        }
    }

    private static String trimToWidth(Font font, String text, int maxWidth) {
        if (text == null || maxWidth <= 12) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisW = font.width(ellipsis);
        String trimmed = font.plainSubstrByWidth(text, Math.max(0, maxWidth - ellipsisW));
        return trimmed + ellipsis;
    }
}
