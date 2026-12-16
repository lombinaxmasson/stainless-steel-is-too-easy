package com.lombinaxmasson.ssite.chemistry;

import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.ItemRef;
import com.lombinaxmasson.ssite.media.RecordCatalog;
import com.lombinaxmasson.ssite.media.RecordTrack;

import java.util.function.Function;
import java.util.function.Predicate;

import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.item;

/** Track selection shared by native recipe providers and registry-independent checks. */
final class RecordManufacturing {
    private RecordManufacturing() {}

    record Selection<T>(T source, RecordTrack track) {}

    static final ItemRef TEMPLATE = item(RecordCatalog.TEMPLATE_PREFIX, RecordCatalog.TEMPLATE_MATERIAL, 1);
    static final ItemRef CUT_MASTER = item("recordCutMaster", "Aluminium", 1);
    static final ItemRef NICKEL_PLATE = item("plate", "Nickel", 1);
    static final ItemRef STAMPER = item("recordStamper", "Nickel", 1);

    static boolean isCarrier(ItemRef item) {
        return TEMPLATE.equals(item) || CUT_MASTER.equals(item) || STAMPER.equals(item);
    }

    static <T> Selection<T> select(Iterable<T> inputs, Predicate<T> accepts,
                                   Function<T, RecordTrack> metadata,
                                   Function<String, RecordTrack> library) {
        for (T candidate : inputs) {
            if (candidate == null || !accepts.test(candidate)) continue;
            RecordTrack bound = metadata.apply(candidate);
            if (bound == null) continue;
            RecordTrack canonical = library.apply(bound.id());
            if (canonical != null && canonical.id().equals(bound.id())) return new Selection<>(candidate, canonical);
        }
        return null;
    }
}
