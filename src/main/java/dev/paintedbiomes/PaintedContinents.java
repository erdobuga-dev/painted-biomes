package dev.paintedbiomes;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Boyanmış dünya aktifse haritadan, değilse vanilla gürültüden continentalness verir. */
public final class PaintedContinents implements DensityFunction {
    public static final KeyDispatchDataCodec<PaintedContinents> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.<PaintedContinents>mapCodec(i -> i.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("vanilla").forGetter(f -> f.vanilla)
            ).apply(i, PaintedContinents::new)));

    private final DensityFunction vanilla;

    public PaintedContinents(DensityFunction vanilla) { this.vanilla = vanilla; }

    @Override
    public double compute(FunctionContext ctx) {
        PaintedMap m = PaintedMap.active();
        return m == null ? vanilla.compute(ctx) : m.continentalness(ctx.blockX(), ctx.blockZ());
    }

    @Override
    public void fillArray(double[] arr, ContextProvider cp) {
        if (PaintedMap.active() == null) vanilla.fillArray(arr, cp);
        else cp.fillAllDirectly(arr, this);
    }

    @Override
    public DensityFunction mapAll(Visitor v) {
        return v.apply(new PaintedContinents(vanilla.mapAll(v)));
    }

    @Override public double minValue() { return Math.min(-1.2, vanilla.minValue()); }
    @Override public double maxValue() { return Math.max(1.0, vanilla.maxValue()); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
