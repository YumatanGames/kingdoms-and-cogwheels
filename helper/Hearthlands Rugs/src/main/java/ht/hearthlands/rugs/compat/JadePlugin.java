package ht.hearthlands.rugs.compat;

import ht.hearthlands.rugs.HearthlandsRugs;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Looking at a rug on the ground shows which animal it was, and for a dragon also the size, instead of only "Animal Rug". */
@WailaPlugin
public class JadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.usePickedResult(HearthlandsRugs.RUG.get());
    }
}
