package dev.paintedbiomes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** continents / erosion / ridges: boyanmış dünya aktifse haritadan, değilse vanilla gürültüden. */
public final class PaintedField implements DensityFunction {
    public static final KeyDispatchDataCodec<PaintedField> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.<PaintedField>mapCodec(i -> i.group(
                    Codec.STRING.fieldOf("kind").forGetter(f -> f.kind),
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("vanilla").forGetter(f -> f.vanilla)
            ).apply(i, PaintedField::new)));

    private final String kind;
    private final DensityFunction vanilla;

    public PaintedField(String kind, DensityFunction vanilla) { this.kind = kind; this.vanilla = vanilla; }

    @Override
    public double compute(FunctionContext ctx) {
        PaintedMap m = PaintedMap.active();
        if (m == null) return vanilla.compute(ctx);
        int x = ctx.blockX(), z = ctx.blockZ();
        switch (kind) {
            case "continents": return m.continentalness(x, z);
            case "erosion": return m.erosion(x, z, (float) vanilla.compute(ctx));
            default: return m.ridges(x, z, (float) vanilla.compute(ctx));
        }
    }

    @Override
    public void fillArray(double[] arr, ContextProvider cp) {
        if (PaintedMap.active() == null) vanilla.fillArray(arr, cp);
        else cp.fillAllDirectly(arr, this);
    }

    @Override
    public DensityFunction mapAll(Visitor v) { return v.apply(new PaintedField(kind, vanilla.mapAll(v))); }

    @Override public double minValue() { return Math.min(-1.2, vanilla.minValue()); }
    @Override public double maxValue() { return Math.max(1.2, vanilla.maxValue()); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
