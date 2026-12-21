package dev.paintedbiomes.client;

import com.google.gson.*;
import com.mojang.blaze3d.platform.NativeImage;
import dev.paintedbiomes.AutoFill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class PainterScreen extends Screen {
    private static final int[] SIZES = {64, 128, 192, 256, 384, 512};
    private static final int[] SCALES = {4, 8, 16, 32, 64};
    private static final String[] TOOLS = {"Fırça", "Doldur", "Dikdörtgen", "Silgi"};
    private static final String[] CLIMATE = {"Ekvator ortada", "Kuzey soğuk", "Düz iklim"};

    private final Screen parent;
    private final List<BiomeCatalog.Entry> pal = BiomeCatalog.get();
    private int w = 256, h = 256, scale = 16, climate = 0;
    private short[] bio;
    private byte[] mask;
    private short[] resolved;
    private int sel = 1, tool = 0, brush = 6, maskVal = 1;
    private boolean layerBiome = true, autoView = false, dirty = true;
    private float zoom = 2f, offX = 0, offY = 0;
    private DynamicTexture tex;
    private NativeImage img;
    private ResourceLocation texId;
    private final Deque<short[][]> undo = new ArrayDeque<>();
    private final List<Integer> view = new ArrayList<>();
    private int scroll = 0;
    private String query = "", status = "";
    private int lastX = -1, lastY = -1, rectX = -1, rectY = -1;
    private boolean painting = false, fitted = false;
    private Button bLayer, bMask, bTool, bW, bH, bScale, bAuto, bClimate;
    private EditBox search;

    public PainterScreen(Screen parent) {
        super(Component.literal("Painted Biomes"));
        this.parent = parent;
        newMap(w, h);
        loadProject();
        refreshView();
    }

    // ---------- harita ----------
    private void newMap(int nw, int nh) {
        w = nw; h = nh;
        bio = new short[w * h];
        mask = new byte[w * h];
        resolved = null; autoView = false; undo.clear();
        if (tex != null) tex.close();
        img = new NativeImage(w, h, false);
        tex = new DynamicTexture(img);
        texId = Minecraft.getInstance().getTextureManager().register("paintedbiomes_canvas", tex);
        dirty = true;
        offX = 0; offY = 0;
        fit();
    }

    private void fit() {
        int cw = Math.max(50, width - 154), ch = Math.max(50, height - 20);
        zoom = Math.max(0.25f, Math.min((float) cw / w, (float) ch / h));
    }

    private int color(int i) {
        if (autoView && resolved != null) return pal.get(resolved[i] - 1).color;
        if (bio[i] != 0) return pal.get(bio[i] - 1).color;
        if (mask[i] == 1) return 0xB5D99C;
        if (mask[i] == 2) return 0x9CC3E6;
        return (((i % w) + (i / w)) & 8) != 0 ? 0x787878 : 0x707070;
    }

    private void refreshTexture() {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = color(y * w + x);
            img.setPixelRGBA(x, y, 0xFF000000 | ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF));
        }
        tex.upload();
        dirty = false;
    }

    // ---------- arayüz ----------
    @Override
    protected void init() {
        if (!fitted) { fit(); fitted = true; }
        int H = height;
        bLayer = addRenderableWidget(Button.builder(Component.empty(), b -> { layerBiome = !layerBiome; labels(); }).bounds(4, 4 + 22, 140, 20).build());
        bMask = addRenderableWidget(Button.builder(Component.empty(), b -> { maskVal = maskVal == 1 ? 2 : 1; labels(); }).bounds(4, 48, 140, 20).build());
        bTool = addRenderableWidget(Button.builder(Component.empty(), b -> { tool = (tool + 1) % TOOLS.length; labels(); }).bounds(4, 70, 140, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-"), b -> { brush = Math.max(1, brush - 1); }).bounds(4, 92, 30, 18).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> { brush = Math.min(60, brush + 1); }).bounds(114, 92, 30, 18).build());
        search = new EditBox(font, 4, 113, 140, 16, Component.literal("Ara"));
        search.setValue(query);
        search.setResponder(s -> { query = s.toLowerCase(); scroll = 0; refreshView(); });
        addRenderableWidget(search);
        bW = addRenderableWidget(Button.builder(Component.empty(), b -> { w = next(SIZES, w); newMap(w, h); labels(); }).bounds(4, H - 92, 68, 20).build());
        bH = addRenderableWidget(Button.builder(Component.empty(), b -> { h = next(SIZES, h); newMap(w, h); labels(); }).bounds(76, H - 92, 68, 20).build());
        bScale = addRenderableWidget(Button.builder(Component.empty(), b -> { scale = next(SCALES, scale); labels(); }).bounds(4, H - 70, 68, 20).build());
        bClimate = addRenderableWidget(Button.builder(Component.empty(), b -> { climate = (climate + 1) % 3; labels(); }).bounds(76, H - 70, 68, 20).build());
        bAuto = addRenderableWidget(Button.builder(Component.empty(), b -> toggleAuto()).bounds(4, H - 48, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Geri al"), b -> undo()).bounds(76, H - 48, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Kaydet"), b -> save()).bounds(4, H - 26, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Kapat"), b -> onClose()).bounds(76, H - 26, 68, 20).build());
        labels();
    }

    private static int next(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return a[(i + 1) % a.length];
        return a[0];
    }

    private void labels() {
        bLayer.setMessage(Component.literal("Katman: " + (layerBiome ? "Biyom" : "Kara/Deniz")));
        bMask.setMessage(Component.literal("Kara/Deniz boyası: " + (maskVal == 1 ? "Kara" : "Deniz")));
        bTool.setMessage(Component.literal("Araç: " + TOOLS[tool]));
        bW.setMessage(Component.literal("Gen: " + w));
        bH.setMessage(Component.literal("Yük: " + h));
        bScale.setMessage(Component.literal("1h=" + scale + "b"));
        bClimate.setMessage(Component.literal(CLIMATE[climate]));
        bAuto.setMessage(Component.literal(autoView ? "Ham görünüm" : "Oto önizle"));
    }

    private void refreshView() {
        view.clear();
        for (int i = 0; i < pal.size(); i++) if (query.isEmpty() || pal.get(i).id.contains(query)) view.add(i);
    }

    private int[] canvas() { return new int[]{150, 4, width - 4, height - 16}; }
    private int[] paletteBox() { return new int[]{4, 132, 144, height - 96}; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        if (dirty) refreshTexture();
        int[] c = canvas();
        g.fill(c[0], c[1], c[2], c[3], 0xFF101010);
        g.enableScissor(c[0], c[1], c[2], c[3]);
        g.blit(texId, (int) (c[0] + offX), (int) (c[1] + offY), (int) (w * zoom), (int) (h * zoom), 0, 0, w, h, w, h);
        int cx = cellX(mx), cy = cellY(my);
        if (inCanvas(mx, my) && cx >= 0 && cy >= 0 && cx < w && cy < h && tool != 1) {
            int r = tool == 2 ? 0 : brush;
            int x0 = (int) (c[0] + offX + (cx - r) * zoom), y0 = (int) (c[1] + offY + (cy - r) * zoom);
            int sz = Math.max(1, (int) ((2 * r + 1) * zoom));
            g.renderOutline(x0, y0, sz, sz, 0xFFFFFFFF);
        }
        g.disableScissor();
        int[] p = paletteBox();
        g.fill(p[0], p[1], p[2], p[3], 0x80000000);
        g.enableScissor(p[0], p[1], p[2], p[3]);
        int rows = (p[3] - p[1]) / 12;
        for (int k = 0; k < rows && scroll + k < view.size(); k++) {
            int idx = view.get(scroll + k);
            BiomeCatalog.Entry e = pal.get(idx);
            int y = p[1] + k * 12;
            if (idx + 1 == sel) g.fill(p[0], y, p[2], y + 12, 0x80FFFFFF);
            g.fill(p[0] + 2, y + 2, p[0] + 10, y + 10, 0xFF000000 | e.color);
            g.drawString(font, e.id.replace("minecraft:", ""), p[0] + 14, y + 2, 0xFFFFFF, false);
        }
        g.disableScissor();
        super.render(g, mx, my, pt);
        g.drawString(font, "Fırça " + brush, 52, 98, 0xFFFFFF, false);
        g.drawString(font, "Dünya: " + (long) w * scale + "x" + (long) h * scale + " blok", 4, 4 + 8 - 8 + 0, 0xFFFFFF, false);
        g.drawString(font, status.isEmpty() ? "Sağ tık: kaydır · Tekerlek: yakınlaştır" : status, 150, height - 12, 0xFFDDDDDD, false);
    }

    // ---------- fare ----------
    private boolean inCanvas(double mx, double my) { int[] c = canvas(); return mx >= c[0] && my >= c[1] && mx < c[2] && my < c[3]; }
    private int cellX(double mx) { return (int) Math.floor((mx - canvas()[0] - offX) / zoom); }
    private int cellY(double my) { return (int) Math.floor((my - canvas()[1] - offY) / zoom); }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        int[] p = paletteBox();
        if (btn == 0 && mx >= p[0] && mx < p[2] && my >= p[1] && my < p[3]) {
            int k = scroll + (int) ((my - p[1]) / 12);
            if (k < view.size()) { sel = view.get(k) + 1; layerBiome = true; tool = tool == 3 ? 0 : tool; labels(); }
            return true;
        }
        if (btn == 0 && inCanvas(mx, my)) {
            snapshot();
            autoView = false; labels();
            int x = cellX(mx), y = cellY(my);
            painting = true; lastX = x; lastY = y;
            if (tool == 1) { fill(x, y); painting = false; }
            else if (tool == 2) { rectX = x; rectY = y; }
            else brush(x, y);
            dirty = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (btn == 1 || btn == 2) { offX += dx; offY += dy; return true; }
        if (btn == 0 && painting && (tool == 0 || tool == 3)) {
            int x = cellX(mx), y = cellY(my);
            int n = Math.max(Math.abs(x - lastX), Math.abs(y - lastY));
            for (int i = 1; i <= n; i++) brush(lastX + (x - lastX) * i / n, lastY + (y - lastY) * i / n);
            lastX = x; lastY = y; dirty = true;
            return true;
        }
        return super.mouseDragged(mx, my, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        if (btn == 0 && painting && tool == 2) {
            int x = cellX(mx), y = cellY(my), v = value();
            for (int j = Math.min(y, rectY); j <= Math.max(y, rectY); j++)
                for (int i = Math.min(x, rectX); i <= Math.max(x, rectX); i++) put(i, j, v);
            dirty = true;
        }
        painting = false;
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int[] p = paletteBox();
        if (mx >= p[0] && mx < p[2] && my >= p[1] && my < p[3]) {
            int rows = (p[3] - p[1]) / 12;
            scroll = Math.max(0, Math.min(Math.max(0, view.size() - rows), scroll - (int) Math.signum(delta) * 3));
            return true;
        }
        if (inCanvas(mx, my)) {
            float nz = Math.max(0.25f, Math.min(16f, delta > 0 ? zoom * 1.15f : zoom / 1.15f));
            float bx = (float) ((mx - canvas()[0] - offX) / zoom), by = (float) ((my - canvas()[1] - offY) / zoom);
            offX = (float) (mx - canvas()[0] - bx * nz); offY = (float) (my - canvas()[1] - by * nz);
            zoom = nz;
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    // ---------- boyama ----------
    private int value() { return tool == 3 ? 0 : layerBiome ? sel : maskVal; }

    private void put(int x, int y, int v) {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        if (layerBiome) bio[y * w + x] = (short) v; else mask[y * w + x] = (byte) v;
    }

    private void brush(int cx, int cy) {
        int v = value();
        for (int y = -brush; y <= brush; y++) for (int x = -brush; x <= brush; x++)
            if (x * x + y * y <= brush * brush) put(cx + x, cy + y, v);
    }

    private void fill(int sx, int sy) {
        if (sx < 0 || sy < 0 || sx >= w || sy >= h) return;
        int v = value();
        int target = layerBiome ? bio[sy * w + sx] : mask[sy * w + sx];
        if (target == v) return;
        ArrayDeque<int[]> st = new ArrayDeque<>();
        st.push(new int[]{sx, sy});
        while (!st.isEmpty()) {
            int[] c = st.pop();
            int x = c[0], y = c[1];
            if (x < 0 || y < 0 || x >= w || y >= h) continue;
            int cur = layerBiome ? bio[y * w + x] : mask[y * w + x];
            if (cur != target) continue;
            put(x, y, v);
            st.push(new int[]{x + 1, y}); st.push(new int[]{x - 1, y}); st.push(new int[]{x, y + 1}); st.push(new int[]{x, y - 1});
        }
    }

    private void snapshot() {
        undo.push(new short[][]{bio.clone(), toShort(mask)});
        if (undo.size() > 25) undo.removeLast();
    }

    private static short[] toShort(byte[] b) { short[] s = new short[b.length]; for (int i = 0; i < b.length; i++) s[i] = b[i]; return s; }

    private void undo() {
        if (undo.isEmpty()) return;
        short[][] s = undo.pop();
        bio = s[0];
        for (int i = 0; i < mask.length; i++) mask[i] = (byte) s[1][i];
        autoView = false; dirty = true; labels();
    }

    // ---------- otomatik / kayıt ----------
    private AutoFill.Pal palView() {
        return new AutoFill.Pal() {
            public int size() { return pal.size(); }
            public String id(int i) { return pal.get(i).id; }
            public boolean land(int i) { return pal.get(i).land; }
            public boolean auto(int i) { return pal.get(i).auto; }
            public float t(int i) { return pal.get(i).t; }
            public float h(int i) { return pal.get(i).h; }
        };
    }

    private short[] resolveNow() {
        return AutoFill.resolve(w, h, scale, bio, mask, palView(), climate, 1, true);
    }

    private void toggleAuto() {
        if (autoView) autoView = false;
        else { resolved = resolveNow(); autoView = true; }
        dirty = true; labels();
    }

    private static JsonArray rle(int[] a) {
        JsonArray r = new JsonArray();
        if (a.length == 0) return r;
        int v = a[0], c = 0;
        for (int x : a) { if (x == v) c++; else { r.add(v); r.add(c); v = x; c = 1; } }
        r.add(v); r.add(c);
        return r;
    }

    private static int[] unrle(JsonArray a, int n) {
        int[] o = new int[n]; int p = 0;
        for (int i = 0; i + 1 < a.size() && p < n; i += 2) { int v = a.get(i).getAsInt(), c = a.get(i + 1).getAsInt(); for (int k = 0; k < c && p < n; k++) o[p++] = v; }
        return o;
    }

    private static Path dir() { return FMLPaths.GAMEDIR.get().resolve("paintedbiomes"); }

    private void save() {
        try {
            Files.createDirectories(dir());
            short[] r = resolveNow();
            LinkedHashMap<Integer, Integer> idx = new LinkedHashMap<>();
            for (short s : r) idx.putIfAbsent((int) s, idx.size());
            JsonArray ids = new JsonArray();
            for (int k : idx.keySet()) ids.add(pal.get(k - 1).id);
            int[] b = new int[w * h], land = new int[w * h];
            for (int i = 0; i < b.length; i++) { b[i] = idx.get((int) r[i]); land[i] = pal.get(r[i] - 1).land ? 1 : 0; }
            JsonObject o = new JsonObject();
            o.addProperty("format", "paintedbiomes-map"); o.addProperty("v", 1);
            o.addProperty("w", w); o.addProperty("h", h); o.addProperty("scale", scale);
            o.add("ids", ids); o.add("biomes", rle(b)); o.add("land", rle(land));
            Files.writeString(dir().resolve("map.json"), o.toString());
            // düzenlenebilir proje
            LinkedHashMap<Integer, Integer> pidx = new LinkedHashMap<>();
            for (short s : bio) if (s != 0) pidx.putIfAbsent((int) s, pidx.size() + 1);
            JsonArray pids = new JsonArray();
            for (int k : pidx.keySet()) pids.add(pal.get(k - 1).id);
            int[] pb = new int[w * h], pm = new int[w * h];
            for (int i = 0; i < pb.length; i++) { pb[i] = bio[i] == 0 ? 0 : pidx.get((int) bio[i]); pm[i] = mask[i]; }
            JsonObject p = new JsonObject();
            p.addProperty("w", w); p.addProperty("h", h); p.addProperty("scale", scale); p.addProperty("climate", climate);
            p.add("ids", pids); p.add("bio", rle(pb)); p.add("mask", rle(pm));
            Files.writeString(dir().resolve("project.json"), p.toString());
            status = "Kaydedildi. Şimdi: Yeni Dünya > Dünya Tipi > Boyanmış Dünya";
        } catch (Exception e) {
            status = "Kayıt hatası: " + e.getMessage();
        }
    }

    private void loadProject() {
        Path f = dir().resolve("project.json");
        if (!Files.exists(f)) return;
        try (Reader r = Files.newBufferedReader(f)) {
            JsonObject p = JsonParser.parseReader(r).getAsJsonObject();
            int nw = p.get("w").getAsInt(), nh = p.get("h").getAsInt();
            scale = p.get("scale").getAsInt();
            climate = p.has("climate") ? p.get("climate").getAsInt() : 0;
            newMap(nw, nh);
            JsonArray ids = p.getAsJsonArray("ids");
            int[] map = new int[ids.size() + 1];
            for (int i = 0; i < ids.size(); i++) {
                String id = ids.get(i).getAsString();
                for (int k = 0; k < pal.size(); k++) if (pal.get(k).id.equals(id)) map[i + 1] = k + 1;
            }
            int[] pb = unrle(p.getAsJsonArray("bio"), w * h), pm = unrle(p.getAsJsonArray("mask"), w * h);
            for (int i = 0; i < w * h; i++) { bio[i] = (short) (pb[i] < map.length ? map[pb[i]] : 0); mask[i] = (byte) pm[i]; }
            status = "Önceki proje yüklendi.";
        } catch (Exception e) {
            status = "Proje okunamadı, boş harita.";
        }
    }

    @Override
    public void onClose() {
        if (tex != null) { tex.close(); tex = null; }
        Minecraft.getInstance().setScreen(parent);
    }
}
