// Halo item IDs come from tags.yml, with an Alice fallback for legacy setups.
PlayerEvents.lethalDamage(function (event) {
    if (event.isCancelled()) {
        return;
    }

    var player = event.entity;
    var found = KubeCraft.hasTagDefinition('kubecraft:halos')
        ? KubeCraft.findTaggedItem(player, 'kubecraft:halos')
        : KubeCraft.findItem(player, 'kubecraft:halo_alice');
    if (!found || !KubeCraft.consume(player, found, 1)) {
        return;
    }

    event.cancel();
    console.info('halo lifesave: ' + player.getName() + ' dmg=' + event.damage + ' from ' + found.slot);
    KubeCraft.setHealth(player, 1.0);
    KubeCraft.effect(player, 'minecraft:absorption', 2400, 4);
    KubeCraft.effect(player, 'minecraft:instant_health', 20, 9);
    KubeCraft.effect(player, 'minecraft:resistance', 1200, 1);
    KubeCraft.effect(player, 'minecraft:fire_resistance', 9600, 0);
    KubeCraft.effect(player, 'minecraft:regeneration', 600, 4);
    KubeCraft.sound(player, 'minecraft:block.respawn_anchor.deplete', 1.0, 1.0);
    KubeCraft.message(player, '§b邦邦卡邦！光环替你挡下了致命一击');
});
