package com.github.quiltservertools.ledger.platform;

import com.github.quiltservertools.ledger.Ledger;
import net.minecraftforge.fml.common.Mod;

@Mod(Ledger.MOD_ID)
public final class LedgerMod {
    public LedgerMod() {
        Ledger.INSTANCE.getLogger();
    }
}
