package ca.bradj.questown.gui;

import ca.bradj.questown.core.network.NetworkCompat;
import ca.bradj.questown.jobs.JobID;
import com.google.common.collect.ImmutableList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public record UIJob(
        JobID jobId,
        ImmutableList<Face> faces,
        ImmutableList<Ingredient> ingredients,
        ImmutableList<Ingredient> tools,
        ResourceLocation roomNameTranslationKey,
        ImmutableList<Ingredient> roomRecipe,
        ImmutableList<ItemStack> result,
        @Nullable String bonusKey
) {
    /** A villager in the job's line: one who knows the job, or one a Block of Progress can teach it next. */
    public record Face(
            UUID villager,
            String name,
            boolean knows
    ) {
    }

    /**
     * The villager an Unlock on this card teaches: the picked one if a Block
     * of Progress can teach them, else the first such face; null when every
     * face already knows the job.
     */
    public @Nullable Face learner(@Nullable UUID picked) {
        Face first = null;
        for (Face f : faces) {
            if (f.knows()) {
                continue;
            }
            if (f.villager().equals(picked)) {
                return f;
            }
            if (first == null) {
                first = f;
            }
        }
        return first;
    }

    /** No villager on the card knows the job yet, and one can learn it. */
    public boolean isLocked() {
        return !faces.isEmpty() && faces.stream().noneMatch(Face::knows);
    }

    public static UIJob fromNetwork(FriendlyByteBuf buf) {
        JobID jobId = NetworkCompat.fromNetworkJobID(buf);
        List<Face> vs = buf.readList(b -> new Face(b.readUUID(), b.readUtf(), b.readBoolean()));
        List<String> in = buf.readList(b -> b.readUtf());
        List<String> tl = buf.readList(b -> b.readUtf());
        ResourceLocation rrName = buf.readResourceLocation();
        List<String> rr = buf.readList(b -> b.readUtf());
        List<ItemStack> result = buf.readList(b -> ca.bradj.questown.mc.Compat.readItem(b));
        String bonusKey = buf.readBoolean() ? buf.readUtf() : null;
        return fromBufferData(jobId, in, tl, vs, rrName, rr, result, bonusKey);
    }

    public static void toNetwork(
            FriendlyByteBuf buf,
            UIJob uiJob
    ) {
        NetworkCompat.toNetwork(buf, uiJob.jobId());
        List<String> ingIDs = uiJob.ingredients().stream().map(Ingredients::toString).toList();
        List<String> toolIDs = uiJob.tools().stream().map(Ingredients::toString).toList();
        List<String> roomRecipe = uiJob.roomRecipe().stream().map(Ingredients::toString).toList();

        buf.writeCollection(uiJob.faces(), (b, v) -> {
            b.writeUUID(v.villager());
            b.writeUtf(v.name());
            b.writeBoolean(v.knows());
        });
        buf.writeCollection(ingIDs, (b, v) -> b.writeUtf(v));
        buf.writeCollection(toolIDs, (b, v) -> b.writeUtf(v));
        buf.writeUtf(uiJob.roomNameTranslationKey().toString());
        buf.writeCollection(roomRecipe, (b, v) -> b.writeUtf(v));
        buf.writeCollection(uiJob.result(), (b, v) -> ca.bradj.questown.mc.Compat.writeItem(b, v));
        buf.writeBoolean(uiJob.bonusKey() != null);
        if (uiJob.bonusKey() != null) {
            buf.writeUtf(uiJob.bonusKey());
        }
    }

    private static @NotNull UIJob fromBufferData(
            JobID jobId,
            List<String> in,
            List<String> tl,
            List<Face> vs,
            ResourceLocation rrNameKey,
            List<String> rr,
            List<ItemStack> result,
            @Nullable String bonusKey
    ) {
        ImmutableList.Builder<Ingredient> bIngredients = ImmutableList.builder();
        ImmutableList.Builder<Ingredient> bTools = ImmutableList.builder();
        ImmutableList.Builder<Ingredient> bRoom = ImmutableList.builder();

        for (String s : in) {
            bIngredients.add(Ingredients.fromString(s));
        }
        for (String s : tl) {
            bTools.add(Ingredients.fromString(s));
        }
        for (String s : rr) {
            bRoom.add(Ingredients.fromString(s));
        }

        return new UIJob(
                jobId,
                ImmutableList.copyOf(vs),
                bIngredients.build(),
                bTools.build(),
                rrNameKey,
                bRoom.build(),
                ImmutableList.copyOf(result),
                bonusKey
        );
    }
}
