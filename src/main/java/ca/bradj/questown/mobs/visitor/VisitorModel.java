package ca.bradj.questown.mobs.visitor;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * The player model, seated when the villager sits (vanilla seats only
 * riders).
 */
class VisitorModel extends PlayerModel<VisitorMobEntity> {

    public VisitorModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(
            VisitorMobEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (entity.isSeated()) {
            this.riding = true;
        }
        super.setupAnim(
                entity,
                limbSwing,
                limbSwingAmount,
                ageInTicks,
                netHeadYaw,
                headPitch
        );
    }
}
