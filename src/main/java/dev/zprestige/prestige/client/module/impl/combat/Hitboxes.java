package dev.zprestige.prestige.client.module.impl.combat;

import dev.zprestige.prestige.client.Prestige.Companion;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.EntityMarginEvent;
import dev.zprestige.prestige.client.event.impl.HitboxEvent;
import dev.zprestige.prestige.client.event.impl.RenderHitboxEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.setting.impl.MultipleSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;

public class Hitboxes extends Module {
   public FloatSetting expand = this.setting("Expand", 0.5F, 0.0F, 5.0F).description("How much to expand the hitboxes");
   public MultipleSetting targets = this.setting("Targets", new String[]{"Players", "Crystals"}, new Boolean[]{true, true})
      .description("What entities to expand the hitboxes of");
   public BooleanSetting render = this.setting("Render Hitboxes", true).description("Renders the hitboxes");
   public FloatSetting distance = this.setting("Distance", 5.0F, 0.1F, 20.0F).description("How far away to render the hitboxes");
   public Entity entity;

   public Hitboxes() {
      super("Hitboxes", Category.Combat, "Expands entity hitboxes");
   }

   @EventListener
   public void event(EntityMarginEvent event) {
      if (!event.equals(this.getMc().player) && (event.getEntity() instanceof EndCrystalEntity || event.getEntity() instanceof PlayerEntity)) {
         if ((!(event.getEntity() instanceof PlayerEntity) || this.targets.getValue("Players") && Companion.getAntiBotManager().isNotBot(event.getEntity()))
            && (!(event.getEntity() instanceof EndCrystalEntity) || this.targets.getValue("Crystals"))) {
            event.setMargin(event.getMargin() + (Float)this.expand.getObject() / 10.0F);
            event.setCancelled();
         }
      }
   }

   @EventListener
   public void event(HitboxEvent event) {
      if (this.entity != event.getEntity()
         || !(Boolean)this.render.getObject()
         || this.entity == null
         || !(this.entity.distanceTo(this.getMc().player) > (Float)this.distance.getObject())) {
         if ((!(event.getEntity() instanceof PlayerEntity) || this.targets.getValue("Players") && Companion.getAntiBotManager().isNotBot(event.getEntity()))
            && (!(event.getEntity() instanceof EndCrystalEntity) || this.targets.getValue("Crystals"))) {
            event.setBox(event.getBox().expand((Float)this.expand.getObject() / 10.0F));
            event.setCancelled();
         }
      }
   }

   @EventListener
   public void event(RenderHitboxEvent event) {
      this.entity = event.getEntity();
   }
}
