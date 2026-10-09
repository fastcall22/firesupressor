package space.wtfbox;

import java.util.ArrayList;
import java.util.HashMap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRules;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;




public class FireSuppressorMod implements ModInitializer {
    public static final String MOD_ID = "firesuppressor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final GameRule<Integer> MAX_PROTECT_RADIUS = GameRuleBuilder
        .forInteger(128)
        .range(2, 512)
        .category(GameRuleCategory.UPDATES)
        .buildAndRegister(Identifier.fromNamespaceAndPath(MOD_ID, "max_protect_radius"));

    public static final int PERSISTENCE_TICKS = 8;


    public static HashMap<PoiManager, ArrayList<ImmutablePair<BlockPos, Integer>>> cache_by_poimanager =
        new HashMap<>();
    public static MinecraftServer server = null;


    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(FireSuppressorMod::on_tick);
    }


    public static boolean any_cauldron_nearby(net.minecraft.server.level.ServerLevel self, BlockPos at) {
        // the game has determined that this fire or lava block will spread fire.
        // check for cauldrons and cancel it, if there are any nearby.
        int protect_radius = self.getGameRules().get(MAX_PROTECT_RADIUS);

        // search nearby cauldrons.  `poi.find` will synchronously load and cache POI tables of unloaded chunks.
        final int PROTECT_RADIUS_SQ = protect_radius * protect_radius;
        final PoiManager poi = self.getPoiManager();
        final var any_poi_cauldron = poi.find(
            holder -> holder.is(PoiTypes.LEATHERWORKER),
            pos -> at.distSqr(pos) < PROTECT_RADIUS_SQ,
            at, protect_radius,
            PoiManager.Occupancy.ANY
        );
        if ( any_poi_cauldron.isPresent() ) {
            return true;
        }

        // check any moving cauldrons
        var cache = cache_by_poimanager.get(poi);
        boolean any_cached_cauldron = (
            cache != null
            && cache.stream().anyMatch(entry -> entry.getLeft().distSqr(at) < PROTECT_RADIUS_SQ)
        );

        return any_cached_cauldron;
    }


    public static void on_poi_removed(PoiManager self, BlockPos pos) {
        if ( FireSuppressorMod.server == null || !self.existsAtPosition(PoiTypes.LEATHERWORKER, pos) ) {
            // not initialized or not a cauldron
            return;
        }

        // insert entry
        var cache = cache_by_poimanager.computeIfAbsent(self, k -> new ArrayList<>());
        int expires = FireSuppressorMod.server.getTickCount() + PERSISTENCE_TICKS;
        cache.add(new ImmutablePair<>(pos, expires));
    }


    public static void on_tick(MinecraftServer server) {
        if ( FireSuppressorMod.server != server ) {
            // invalidate cache if (for whatever reason) the server changes
            FireSuppressorMod.server = server;
            FireSuppressorMod.cache_by_poimanager = new HashMap<>();
        }


        // remove expired entries in each dimension
        int tick_at = server.getTickCount();
        for ( var entries : cache_by_poimanager.values() ) {
            entries.removeIf(pos_expires_pair -> tick_at >= pos_expires_pair.getRight());
        }
    }
}
