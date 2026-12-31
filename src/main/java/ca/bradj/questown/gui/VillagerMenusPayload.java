package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.VillagerStatsData;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The villager menus' network data. The client builds the menus from it, not from the local entity, which may have despawned. */
public final class VillagerMenusPayload {
    public final int entityId;
    public final UUID villager;
    public final JobID jobId;
    public final int invSize;
    public final Collection<UIQuest> quests;
    public final BlockPos flagPos;
    public final VillagerStatsData stats;
    public final VillagerEconomicsData econ;
    public final boolean showBlockOfProgressTab;
    public final boolean showSkillsTab;
    public final boolean showInventoryTab;
    public final boolean jobChangeAlreadyPending;
    public final List<Boolean> slotLocks;
    /** The villager's "Villager N" name; empty when it has none. */
    public final String villagerDisplayName;
    /** Red dot on the change-job tab. */
    public final boolean changeRootAttention;
    // The job a Block of Progress spend is promised to give, or "".
    public final String promisedRoot;
    /** False while onboarding hides the change-job tab from this villager. */
    public final boolean showChangeRootTab;
    public final ChangeRootTabBehaviour changeRootTab;
    /** Opened from the flag: the flag's Block of Progress count, spent instead of the player's. Zero otherwise. */
    public final int flagBops;
    /**
     * Lets this villager's {@link JobChangeConfirmMenu} show the school
     * button.
     */
    public final boolean canChooseJobAtSchool;
    /** The icon on each change-profession root button, by root. */
    public final ImmutableMap<String, Ingredient> rootIcons;

    public VillagerMenusPayload(
            int entityId,
            UUID villager,
            JobID jobId,
            int invSize,
            Collection<UIQuest> quests,
            BlockPos flagPos,
            VillagerStatsData stats,
            VillagerEconomicsData econ,
            boolean showBlockOfProgressTab,
            boolean showSkillsTab,
            boolean showInventoryTab,
            boolean jobChangeAlreadyPending,
            List<Boolean> slotLocks,
            String villagerDisplayName,
            boolean changeRootAttention,
            String promisedRoot,
            boolean showChangeRootTab,
            ChangeRootTabBehaviour changeRootTab,
            int flagBops,
            boolean canChooseJobAtSchool,
            Map<String, Ingredient> rootIcons
    ) {
        this.entityId = entityId;
        this.villager = villager;
        this.jobId = jobId;
        this.invSize = invSize;
        this.quests = quests;
        this.flagPos = flagPos;
        this.stats = stats;
        this.econ = econ;
        this.showBlockOfProgressTab = showBlockOfProgressTab;
        this.showSkillsTab = showSkillsTab;
        this.showInventoryTab = showInventoryTab;
        this.jobChangeAlreadyPending = jobChangeAlreadyPending;
        this.slotLocks = slotLocks;
        this.villagerDisplayName = villagerDisplayName == null ? "" : villagerDisplayName;
        this.changeRootAttention = changeRootAttention;
        this.promisedRoot = promisedRoot;
        this.showChangeRootTab = showChangeRootTab;
        this.changeRootTab = changeRootTab;
        this.flagBops = flagBops;
        this.canChooseJobAtSchool = canChooseJobAtSchool;
        this.rootIcons = ImmutableMap.copyOf(rootIcons);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeUUID(villager);
        buf.writeUtf(jobId.rootId());
        buf.writeUtf(jobId.jobId());
        buf.writeInt(invSize);
        int questCount = quests.size();
        buf.writeInt(questCount);
        if (questCount > 0) {
            UIQuest.Serializer ser = new UIQuest.Serializer();
            for (UIQuest q : quests) {
                // Null is sent as the BROKEN quest.
                buf.writeResourceLocation(q == null ? SpecialQuests.BROKEN : q.getWantedId());
                ser.toNetwork(buf, q);
            }
        }
        buf.writeInt(flagPos.getX());
        buf.writeInt(flagPos.getY());
        buf.writeInt(flagPos.getZ());
        VillagerStatsMenu.write(stats, buf);
        buf.writeBoolean(showBlockOfProgressTab);
        buf.writeBoolean(showSkillsTab);
        buf.writeBoolean(showInventoryTab);
        buf.writeBoolean(jobChangeAlreadyPending);
        buf.writeVarInt(slotLocks.size());
        for (Boolean locked : slotLocks) {
            buf.writeBoolean(locked);
        }
        buf.writeUtf(villagerDisplayName);
        buf.writeBoolean(changeRootAttention);
        buf.writeUtf(promisedRoot);
        buf.writeBoolean(showChangeRootTab);
        changeRootTab.write(buf);
        buf.writeInt(flagBops);
        buf.writeBoolean(canChooseJobAtSchool);
        writeRootIcons(buf, rootIcons);
    }

    public static VillagerMenusPayload read(FriendlyByteBuf buf) {
        int entityId = buf.readInt();
        UUID villager = buf.readUUID();
        JobID jobId = new JobID(buf.readUtf(), buf.readUtf());
        int invSize = buf.readInt();
        int questCount = buf.readInt();
        Collection<UIQuest> quests;
        if (questCount == 0) {
            quests = ImmutableList.of();
        } else {
            quests = buf.readCollection(
                    c -> new ArrayList<>(questCount), b -> {
                        ResourceLocation id = b.readResourceLocation();
                        return new UIQuest.Serializer().fromNetwork(id, b);
                    }
            );
            ((List<UIQuest>) quests).sort(UIQuest::compareTo);
        }
        BlockPos flagPos = new BlockPos(buf.readInt(), buf.readInt(), buf.readInt());
        VillagerStatsData stats = VillagerStatsMenu.read(buf);
        // Economics data is sent separately.
        VillagerEconomicsData econ = VillagerEconomicsData.none();
        boolean showBlockOfProgressTab = buf.readBoolean();
        boolean showSkillsTab = buf.readBoolean();
        boolean showInventoryTab = buf.readBoolean();
        boolean jobChangeAlreadyPending = buf.readBoolean();
        int lockCount = buf.readVarInt();
        List<Boolean> slotLocks = new ArrayList<>(lockCount);
        for (int i = 0; i < lockCount; i++) {
            slotLocks.add(buf.readBoolean());
        }
        String villagerDisplayName = buf.readUtf();
        boolean changeRootAttention = buf.readBoolean();
        String promisedRoot = buf.readUtf();
        boolean showChangeRootTab = buf.readBoolean();
        ChangeRootTabBehaviour changeRootTab = ChangeRootTabBehaviour.read(buf);
        int flagBops = buf.readInt();
        boolean canChooseJobAtSchool = buf.readBoolean();
        Map<String, Ingredient> rootIcons = readRootIcons(buf);
        return new VillagerMenusPayload(
                entityId,
                villager,
                jobId,
                invSize,
                quests,
                flagPos,
                stats,
                econ,
                showBlockOfProgressTab,
                showSkillsTab,
                showInventoryTab,
                jobChangeAlreadyPending,
                slotLocks,
                villagerDisplayName,
                changeRootAttention,
                promisedRoot,
                showChangeRootTab,
                changeRootTab,
                flagBops,
                canChooseJobAtSchool,
                rootIcons
        );
    }

    private static void writeRootIcons(
            FriendlyByteBuf buf,
            Map<String, Ingredient> rootIcons
    ) {
        buf.writeMap(
                rootIcons,
                FriendlyByteBuf::writeUtf,
                (b, icon) -> Ingredients.toNetwork(icon, b)
        );
    }

    private static Map<String, Ingredient> readRootIcons(FriendlyByteBuf buf) {
        return buf.readMap(FriendlyByteBuf::readUtf, Ingredients::fromNetwork);
    }
}
