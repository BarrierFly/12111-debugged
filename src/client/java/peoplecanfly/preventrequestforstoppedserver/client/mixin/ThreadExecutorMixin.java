package peoplecanfly.preventrequestforstoppedserver.client.mixin;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import net.minecraft.util.thread.ThreadExecutor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import peoplecanfly.preventrequestforstoppedserver.client.ServerRequestGuard;

@Mixin(ThreadExecutor.class)
public abstract class ThreadExecutorMixin {
	@Inject(method = "execute(Ljava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true)
	private void prss$blockExecute(Runnable task, CallbackInfo ci) {
		if (ServerRequestGuard.blockTask((ThreadExecutor<?>) (Object) this, "execute()", task)) {
			ci.cancel();
		}
	}

	@Inject(method = "send(Ljava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true)
	private void prss$blockSend(Runnable task, CallbackInfo ci) {
		if (ServerRequestGuard.blockTask((ThreadExecutor<?>) (Object) this, "send()", task)) {
			ci.cancel();
		}
	}

	@Inject(
		method = "submit(Ljava/util/function/Supplier;)Ljava/util/concurrent/CompletableFuture;",
		at = @At("HEAD"),
		cancellable = true
	)
	private void prss$blockSubmitSupplier(Supplier<?> task, CallbackInfoReturnable<CompletableFuture<?>> cir) {
		if (ServerRequestGuard.blockTask((ThreadExecutor<?>) (Object) this, "submit(Supplier)", task)) {
			cir.setReturnValue(CompletableFuture.completedFuture(null));
		}
	}

	@Inject(
		method = "submit(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;",
		at = @At("HEAD"),
		cancellable = true
	)
	private void prss$blockSubmitRunnable(Runnable task, CallbackInfoReturnable<CompletableFuture<?>> cir) {
		if (ServerRequestGuard.blockTask((ThreadExecutor<?>) (Object) this, "submit(Runnable)", task)) {
			cir.setReturnValue(CompletableFuture.completedFuture(null));
		}
	}

	@Inject(method = "submitAndJoin(Ljava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true)
	private void prss$blockSubmitAndJoin(Runnable task, CallbackInfo ci) {
		if (ServerRequestGuard.blockTask((ThreadExecutor<?>) (Object) this, "submitAndJoin()", task)) {
			ci.cancel();
		}
	}
}
