package dev.scriptorium;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import mekanism.api.RelativeSide;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.machine.TileEntityCrusher;
final class IndustriousMekTest {
    static void power(ServerLevel level,BlockPos pos){
        var crusher=(TileEntityCrusher)level.getBlockEntity(pos);
        var config=crusher.getConfig().getConfig(TransmissionType.ITEM);
        config.setDataType(DataType.INPUT,RelativeSide.TOP);config.setDataType(DataType.OUTPUT,RelativeSide.BOTTOM);
        level.invalidateCapabilities(pos);
        var energy=crusher.getEnergyContainer();energy.setEnergy(energy.getMaxEnergy());
    }
}
