package com.axion.regionlock.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class RegionConfigScreen extends Screen {
    private EditBox nameBox, widthBox, heightBox, lengthBox, itemBox, countBox;

    public RegionConfigScreen() {
        super(Component.literal("RegionLock - Cấu hình vùng"));
    }

    @Override
    protected void init() {
        int cx = width / 2;
        nameBox = addEditBox(cx - 100, 42, 200, "Tên vùng", RegionClient.name);
        widthBox = addEditBox(cx - 100, 78, 60, "Rộng", Integer.toString(RegionClient.width));
        heightBox = addEditBox(cx - 30, 78, 60, "Cao", Integer.toString(RegionClient.height));
        lengthBox = addEditBox(cx + 40, 78, 60, "Dài", Integer.toString(RegionClient.length));
        itemBox = addEditBox(cx - 100, 114, 200, "Item ID (vd: minecraft:diamond)", RegionClient.itemId);
        countBox = addEditBox(cx - 100, 150, 200, "Số lượng", Integer.toString(RegionClient.count));

        addRenderableWidget(Button.builder(Component.literal("Xem trước vùng"), b -> {
            if (!readValues()) return;
            RegionClient.previewing = true;
            onClose();
        }).bounds(cx - 100, 190, 200, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Hủy"), b -> onClose())
                .bounds(cx - 100, 216, 200, 20).build());
    }

    private EditBox addEditBox(int x, int y, int w, String hint, String value) {
        EditBox box = new EditBox(font, x, y, w, 20, Component.literal(hint));
        box.setHint(Component.literal(hint));
        box.setValue(value);
        addRenderableWidget(box);
        return box;
    }

    private boolean readValues() {
        try {
            int w = Integer.parseInt(widthBox.getValue());
            int h = Integer.parseInt(heightBox.getValue());
            int l = Integer.parseInt(lengthBox.getValue());
            int c = Integer.parseInt(countBox.getValue());
            if (w < 1 || w > 128 || h < 1 || h > 128 || l < 1 || l > 128 || c < 1) throw new NumberFormatException();
            RegionClient.name = nameBox.getValue();
            RegionClient.width = w; RegionClient.height = h; RegionClient.length = l;
            RegionClient.itemId = itemBox.getValue().trim();
            RegionClient.count = c;
            return true;
        } catch (NumberFormatException ex) {
            if (minecraft != null && minecraft.player != null)
                minecraft.player.displayClientMessage(Component.literal("§cKích thước/số lượng phải là số hợp lệ."), true);
            return false;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 18, 0xFFFFFF);
        graphics.drawString(font, "K: mở cấu hình | J: xác nhận khóa khi đang xem trước", width / 2 - 145, 246, 0xAAAAAA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
