const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
for (const file of ['src/main/resources/scripts/halo_lifesave.js', 'examples/halo-content/scripts/halos/lifesave.js']) {
    for (const scenario of ['missing', 'rejected', 'success', 'legacy']) {
        const actions = [];
        let callback, cancelled = false;
        const event = { entity: {}, isCancelled: () => cancelled, cancel() { cancelled = true; actions.push('cancel'); } };
        vm.runInNewContext(fs.readFileSync(file, 'utf8'), {
            PlayerEvents: { lethalDamage(fn) { callback = fn; } },
            KubeCraft: {
                hasTagDefinition: () => scenario !== 'legacy',
                findTaggedItem(_, tag) { assert.equal(tag, 'kubecraft:halos'); return scenario === 'missing' ? null : {}; },
                findItem(_, id) { assert.equal(id, 'kubecraft:halo_alice'); return {}; },
                consume(_, found, count) { assert.ok(found); assert.equal(count, 1); actions.push('consume'); return scenario !== 'rejected'; },
                setHealth() { actions.push('health'); }, effect() {}, sound() {}, message() {},
            }
        });
        callback(event);
        callback(event);
        assert.deepEqual(actions, scenario === 'missing' ? [] : scenario === 'rejected'
            ? ['consume', 'consume'] : ['consume', 'cancel', 'health']);
    }
}
console.log('Both halo scripts passed all 8 regression scenarios');
