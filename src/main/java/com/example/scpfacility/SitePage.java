package com.example.scpfacility;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import java.util.ArrayList;
import java.util.List;

/** One page of the facility system, made on the server and only drawn by the client. */
public class SitePage {
    public static class Button {
        final ITextComponent label;
        final String command;

        Button(ITextComponent label, String command) {
            this.label = label;
            this.command = command;
        }
    }

    public static class Row {
        ITextComponent text = StringTextComponent.EMPTY;
        ITextComponent value = StringTextComponent.EMPTY;
        int color = 0xD6E7F2;
        /** 0-100 draws a bar, -1 none. */
        int meter = -1;
        int[] chart = new int[0];
        final List<Button> buttons = new ArrayList<>();

        Row value(ITextComponent v) {
            value = v;
            return this;
        }

        Row value(String v) {
            return value(new StringTextComponent(v));
        }

        Row color(int c) {
            color = c;
            return this;
        }

        Row meter(int m) {
            meter = Math.max(0, Math.min(100, m));
            return this;
        }

        Row button(ITextComponent label, String command) {
            buttons.add(new Button(label, command));
            return this;
        }
    }

    public BlockRef at;
    String section = "dashboard";
    int level;
    int alert;
    final List<String> menu = new ArrayList<>();
    final List<Row> rows = new ArrayList<>();
    /** Map: rooms as x1, z1, x2, z2 with a name, and people as x, z, colour. */
    final List<int[]> rooms = new ArrayList<>();
    final List<String> names = new ArrayList<>();
    final List<int[]> dots = new ArrayList<>();

    /** Where the terminal stands; 0 for the tablet. */
    public static class BlockRef {
        final long pos;

        BlockRef(long pos) {
            this.pos = pos;
        }
    }

    Row row(ITextComponent text) {
        Row row = new Row();
        row.text = text;
        rows.add(row);
        return row;
    }

    public void write(PacketBuffer buf) {
        buf.writeLong(at.pos);
        buf.writeUtf(section, 64);
        buf.writeByte(level);
        buf.writeByte(alert);
        buf.writeVarInt(menu.size());
        for (String id : menu) buf.writeUtf(id, 32);
        buf.writeVarInt(rows.size());
        for (Row row : rows) {
            buf.writeComponent(row.text);
            buf.writeComponent(row.value);
            buf.writeInt(row.color);
            buf.writeInt(row.meter);
            buf.writeVarIntArray(row.chart);
            buf.writeVarInt(row.buttons.size());
            for (Button button : row.buttons) {
                buf.writeComponent(button.label);
                buf.writeUtf(button.command, 128);
            }
        }
        buf.writeVarInt(rooms.size());
        for (int i = 0; i < rooms.size(); i++) {
            buf.writeVarIntArray(rooms.get(i));
            buf.writeUtf(names.get(i), 64);
        }
        buf.writeVarInt(dots.size());
        for (int[] dot : dots) buf.writeVarIntArray(dot);
    }

    public static SitePage read(PacketBuffer buf) {
        SitePage page = new SitePage();
        page.at = new BlockRef(buf.readLong());
        page.section = buf.readUtf(64);
        page.level = buf.readByte();
        page.alert = buf.readByte();
        for (int i = buf.readVarInt(); i > 0; i--) page.menu.add(buf.readUtf(32));
        for (int i = buf.readVarInt(); i > 0; i--) {
            Row row = page.row(buf.readComponent());
            row.value = buf.readComponent();
            row.color = buf.readInt();
            row.meter = buf.readInt();
            row.chart = buf.readVarIntArray();
            for (int k = buf.readVarInt(); k > 0; k--) row.button(buf.readComponent(), buf.readUtf(128));
        }
        for (int i = buf.readVarInt(); i > 0; i--) {
            page.rooms.add(buf.readVarIntArray());
            page.names.add(buf.readUtf(64));
        }
        for (int i = buf.readVarInt(); i > 0; i--) page.dots.add(buf.readVarIntArray());
        return page;
    }
}
