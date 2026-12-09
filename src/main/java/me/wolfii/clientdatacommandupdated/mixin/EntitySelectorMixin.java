package me.wolfii.clientdatacommandupdated.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.wolfii.clientdatacommandupdated.ClientEntitySelector;
import me.wolfii.clientdatacommandupdated.FabricClientCommandSourceStack;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

@Mixin(EntitySelector.class)
public abstract class EntitySelectorMixin implements ClientEntitySelector {
    @Shadow
    @Final
    private @Nullable String playerName;

    @Shadow
    @Final
    private @Nullable UUID entityUUID;

    @Shadow
    @Final
    private Function<Vec3, Vec3> position;
    @Shadow
    @Final
    private boolean currentEntity;
    @Shadow
    @Final
    private EntityTypeTest<Entity, ?> type;
    @Shadow
    @Final
    private boolean includesEntities;

    @Shadow
    @Nullable
    protected abstract AABB getAbsoluteAabb(Vec3 pos);

    @Shadow
    protected abstract Predicate<Entity> getPredicate(Vec3 pos, @Nullable AABB absoluteAabb, @Nullable FeatureFlagSet enabledFeatures);

    @Shadow
    protected abstract int getResultLimit();

    @Shadow
    protected abstract <T extends Entity> List<T> sortAndLimit(Vec3 pos, List<T> result);

    @WrapMethod(method = "checkPermissions")
    private void overrideCheckPermissions(PermissionSetSupplier sender, Operation<Void> original) {
        if (!(sender instanceof FabricClientCommandSourceStack)) original.call(sender);
    }

    @WrapMethod(method = "findEntities")
    private List<? extends Entity> overrideFindEntities(CommandSourceStack sender, Operation<List<? extends Entity>> original) {
        if (!(sender instanceof FabricClientCommandSourceStack clientSender)) return original.call(sender);
        return this.clientdatacommandupdated$findEntitiesClient(clientSender);
    }

    /**
     * Client-side reimplementation of {@link EntitySelector#findEntities(CommandSourceStack)}.
     * <p>
     * Duplication of vanilla code chosen over compatible mixins for simplicity.
     */
    @Unique
    private List<? extends Entity> clientdatacommandupdated$findEntitiesClient(FabricClientCommandSourceStack sender) {
        if (!this.includesEntities) return this.clientdatacommandupdated$findPlayersClient(sender);

        if (this.playerName != null) return this.clientdatacommandupdated$getMatchingPlayerByNameAsList(sender);

        if (this.entityUUID != null) {
            Entity entity = this.clientdatacommandupdated$getMatchingEntityByUUID(sender);
            return entity == null ? List.of() : List.of(entity);
        }

        Vec3 pos = this.position.apply(sender.getPosition());
        AABB absoluteAabb = this.getAbsoluteAabb(pos);
        if (this.currentEntity) {
            Predicate<Entity> predicate = this.getPredicate(pos, absoluteAabb, null);
            Entity entity = sender.getEntity();
            return entity != null && predicate.test(entity) ? List.of(entity) : List.of();
        }

        Predicate<Entity> predicate = this.getPredicate(pos, absoluteAabb, sender.enabledFeatures());
        List<Entity> result = new ObjectArrayList<>();
        this.clientdatacommandupdated$addEntities(result, sender, absoluteAabb, predicate);
        return this.sortAndLimit(pos, result);
    }

    @Override
    public Player clientdatacommandupdated$findSinglePlayerClient(FabricClientCommandSourceStack sender) throws CommandSyntaxException {
        List<? extends Player> players = this.clientdatacommandupdated$findPlayersClient(sender);
        if (players.size() != 1) throw EntityArgument.NO_PLAYERS_FOUND.create();
        else return players.getFirst();
    }

    /**
     * Client-side reimplementation of {@link EntitySelector#findPlayers(CommandSourceStack)}.
     * <p>
     * Duplication of vanilla code chosen over compatible mixins for simplicity.
     */
    @Override
    public List<? extends Player> clientdatacommandupdated$findPlayersClient(FabricClientCommandSourceStack sender) {
        if (this.playerName != null) return this.clientdatacommandupdated$getMatchingPlayerByNameAsList(sender);

        if (this.entityUUID != null) {
            Entity entity = this.clientdatacommandupdated$getMatchingEntityByUUID(sender);
            return (entity instanceof Player player) ? List.of(player) : List.of();
        }

        Vec3 pos = this.position.apply(sender.getPosition());
        AABB absoluteAabb = this.getAbsoluteAabb(pos);
        Predicate<Entity> predicate = this.getPredicate(pos, absoluteAabb, null);
        if (this.currentEntity) return sender.getEntity() instanceof Player player && predicate.test(player) ? List.of(player) : List.of();

        List<Player> result = new ObjectArrayList<>();
        for (Player player : sender.getClientSource().getLevel().players()) {
            if (predicate.test(player)) {
                result.add(player);
                if (result.size() >= this.getResultLimit()) {
                    return result;
                }
            }
        }

        return this.sortAndLimit(pos, result);
    }

    @Unique
    private void clientdatacommandupdated$addEntities(List<Entity> result, FabricClientCommandSourceStack sender, AABB absoluteAabb, Predicate<Entity> predicate) {
        if (absoluteAabb != null) {
            sender
                .getClientSource()
                .getLevel()
                .getEntities(
                    this.type,
                    absoluteAabb,
                    predicate,
                    result,
                    this.getResultLimit()
                );
        } else {
            for (Entity entity : sender.getClientSource().getLevel().entitiesForRendering()) {
                if (result.size() >= this.getResultLimit()) break;
                if (predicate.test(entity)) {
                    result.add(entity);
                }
            }
        }
    }

    @Unique
    private List<? extends Player> clientdatacommandupdated$getMatchingPlayerByNameAsList(FabricClientCommandSourceStack sender) {
        return sender
            .getClientSource()
            .getLevel()
            .players()
            .stream()
            .filter(it -> it.getGameProfile().name().equalsIgnoreCase(this.playerName))
            .limit(1)
            .toList();
    }

    @Unique
    private @Nullable Entity clientdatacommandupdated$getMatchingEntityByUUID(FabricClientCommandSourceStack sender) {
        return sender.getClientSource().getLevel().getEntity(Objects.requireNonNull(this.entityUUID));
    }
}
