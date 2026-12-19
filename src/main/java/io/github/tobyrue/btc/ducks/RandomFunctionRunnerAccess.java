package io.github.tobyrue.btc.ducks;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.List;

public interface RandomFunctionRunnerAccess {
    void btc$runRandomFunction(ServerWorld world);
    List<Identifier> getBtc$functions();
    float getBtc$chanceToRun();
}
