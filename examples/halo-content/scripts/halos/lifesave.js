// KubeCraft 脚本：所有光环的不死图腾式保命效果
//
// 任意光环戴在头盔位、或拿在主手/副手，受到致命伤害时触发：
// 取消这次伤害、血量设回 1、给一组保命效果、消耗掉触发的那一个光环。
var HALOS = [
    'kubecraft:halo_alice',
    'kubecraft:halo_kei',
    'kubecraft:halo_hoshino'
];

EntityEvents.hurt(function (event) {
    if (!event.isPlayer()) {
        return;
    }
    // 伤害不足以致死就交给原版处理
    if (event.damage < event.health) {
        return;
    }

    var player = event.entity;
    // 标签 kubecraft:halos 覆盖所有光环，新增光环时只需改 tags.yml
    var found = KubeCraft.findTaggedItem(player, 'kubecraft:halos');
    console.info('lifesave check: ' + player.getName() + ' dmg=' + event.damage + ' hp=' + event.health
        + ' found=' + (found ? found.stack.type + '@' + found.slot : 'none'));
    if (!found) {
        return;
    }

    event.cancel();
    player.setHealth(1.0);

    KubeCraft.effect(player, 'minecraft:absorption', 2400, 4);
    KubeCraft.effect(player, 'minecraft:instant_health', 20, 9);
    KubeCraft.effect(player, 'minecraft:resistance', 1200, 1);
    KubeCraft.effect(player, 'minecraft:fire_resistance', 9600, 0);
    KubeCraft.effect(player, 'minecraft:regeneration', 600, 4);

    KubeCraft.sound(player, 'minecraft:block.respawn_anchor.deplete', 1.0, 1.0);
    KubeCraft.message(player, '§b邦邦卡邦！光环替你挡下了致命一击');

    KubeCraft.consume(player, found, 1);
    console.info('halo saved ' + player.getName() + ' from ' + event.damage + ' damage (' + found.slot + ')');
});