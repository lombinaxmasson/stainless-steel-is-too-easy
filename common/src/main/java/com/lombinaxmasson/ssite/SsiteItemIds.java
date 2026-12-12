package com.lombinaxmasson.ssite;

import com.lombinaxmasson.ssite.media.RecordCatalog;

import java.util.List;

/** Items registered directly by both loaders, outside the machine and material declarations. */
public final class SsiteItemIds {
    public static final String WIND_ROTOR = "fiberglass_wind_rotor";
    public static final List<String> STANDALONE = List.of(WIND_ROTOR, RecordCatalog.VINYL_ITEM, RecordCatalog.CD_ITEM);

    private SsiteItemIds() {}
}
