package com.lombinaxmasson.ssite.machine;

/** Electrical packet ratings and total auxiliary throughput of a formed process reactor. */
public enum ReactorTier {
    IV("", 5, 8_192, 4_096, 1_024),
    LUV("_luv", 6, 32_768, 8_192, 2_048),
    ZPM("_zpm", 7, 131_072, 16_384, 4_096),
    UV("_uv", 8, 524_288, 32_768, 8_192);

    private final String type;
    private final int tier;
    private final long voltage, heatLimit, kineticLimit;

    ReactorTier(String suffix, int tier, long voltage, long heatLimit, long kineticLimit) {
        this.type = ExoticProcessCatalog.LARGE_REACTOR + suffix;
        this.tier = tier;
        this.voltage = voltage;
        this.heatLimit = heatLimit;
        this.kineticLimit = kineticLimit;
    }

    public String type() { return type; }
    public int tier() { return tier; }
    public long voltage() { return voltage; }
    public long heatLimit() { return heatLimit; }
    public long kineticLimit() { return kineticLimit; }

    public static ReactorTier of(String type) {
        if (IV.type.equals(type)) return IV;
        if (LUV.type.equals(type)) return LUV;
        if (ZPM.type.equals(type)) return ZPM;
        if (UV.type.equals(type)) return UV;
        return null;
    }
}
