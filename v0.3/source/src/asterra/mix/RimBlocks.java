package asterra.mix;

import asterra.Rim;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class RimBlocks {
    @Inject(method="getBlockState",at=@At("HEAD"),cancellable=true)
    private void asterra_read(BlockPos pos,CallbackInfoReturnable<BlockState> result){
        var p=Rim.peer((Level)(Object)this,pos);
        if(p!=null)result.setReturnValue(p.world().getBlockState(p.position()).rotate(Rim.inverse(p.rotation())));
    }
    @Inject(method="getFluidState",at=@At("HEAD"),cancellable=true)
    private void asterra_fluid(BlockPos pos,CallbackInfoReturnable<FluidState> result){
        var p=Rim.peer((Level)(Object)this,pos);
        if(p!=null)result.setReturnValue(p.world().getFluidState(p.position()));
    }
    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At("HEAD"),cancellable=true)
    private void asterra_write(BlockPos pos,BlockState state,int flags,int depth,CallbackInfoReturnable<Boolean> result){
        var p=Rim.peer((Level)(Object)this,pos);
        if(p!=null)result.setReturnValue(p.world().setBlock(p.position(),state.rotate(p.rotation()),flags,depth));
    }
}
