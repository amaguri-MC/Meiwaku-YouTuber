#!/usr/bin/env python3
"""extra が使った 26.2 API を apidump で照合し、agent/tasks/extra/api_used.md を出力する。
1) src/extra の全 import が apidump のクラスとして実在するか  2) 自信のないメソッド・フィールドを「クラス#メンバー → apidump の行」で記録。"""
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
DUMPS = ['/home/claude/apidump/minecraft', '/home/claude/apidump/minecraft-client', '/home/claude/apidump/fabric']
SRC = [os.path.join(ROOT, 'src', 'extra')]
OUT = os.path.join(ROOT, 'agent', 'tasks', 'extra', 'api_used.md')

_cache = {}


def class_block(fq):
    """fq（ネストは $）のクラス宣言から閉じ括弧までの行。"""
    if fq in _cache:
        return _cache[fq]
    pk, _, cn = fq.rpartition('.')
    res = None
    for r in DUMPS:
        f = os.path.join(r, pk.replace('.', '/') + '.txt')
        if not os.path.exists(f):
            continue
        out, on = [], False
        for l in open(f, encoding='utf-8', errors='replace').read().split('\n'):
            if re.match(r'^(public |protected |private |final |abstract |static |sealed |non-sealed )*(class|interface|enum|record) ' + re.escape(fq) + r'(\s|<|$)', l):
                on = True
            if on:
                out.append(l)
                if l == '}':
                    break
        if out:
            res = out
            break
    _cache[fq] = res
    return res


def short(line):
    return re.sub(r'\b(?:net\.minecraft|com\.mojang|net\.fabricmc\.fabric\.api)\.', '', line.strip())


def main():
    # 1) import
    imports = set()
    for root in SRC:
        for dp, _, fns in os.walk(root):
            for fn in fns:
                if fn.endswith('.java'):
                    for m in re.finditer(r'^import ([\w.]+);', open(os.path.join(dp, fn), encoding='utf-8').read(), re.M):
                        imports.add(m.group(1))
    ext = [i for i in imports if i.startswith(('net.minecraft', 'net.fabricmc.fabric', 'com.mojang.blaze3d', 'com.mojang.math'))]
    missing = []
    for i in sorted(ext):
        # ネストクラスは $ 形式でも探す
        parts = i.split('.')
        found = False
        for k in range(len(parts), 3, -1):
            fq = '.'.join(parts[:k - 1]) + '.' + parts[k - 1] if False else None
        fq = i
        if class_block(fq) is None:
            # ネスト: 最後の . を $ に
            fq2 = i.rsplit('.', 1)[0] + '$' + i.rsplit('.', 1)[1]
            if class_block(fq2) is None:
                missing.append(i)
    lines = ['# extra: 使った 26.2 API（apidump で確認）', '',
             '検証方法:',
             f'1. `tools/extra/check_api.py` が src/extra の全 import（Minecraft / Fabric API 系 {len(ext)} クラス）を apidump と照合: **見つからないもの {len(missing)} 件**' + (' → ' + ', '.join(missing) if missing else ''),
             '2. 下の一覧は「クラス#メンバー → apidump の行」（`/home/claude/apidump` の javap 出力。パッケージ接頭辞 net.minecraft. は省略）。同じ check_api.py が機械的に照合して書き出す。',
             '3. さらに `tools/extra/test/typecheck.sh` で apidump から生成したスタブ（7558 クラス）に対し extra の全 Java（main + client）を javac で型チェック済み。'
             ' **extra のソースに関するエラーは Brigadier（com.mojang.brigadier。apidump に無い外部ライブラリ）由来の ExtraCommands のみ**。メソッド名・シグネチャ・戻り値型・ジェネリクスは apidump と一致。',
             '   ※ 実際の Gradle ビルドは未実施（ここでは不可）。', '',
             'Mixin: **使っていない**（`meiwaku.extra.mixins.json` / `meiwaku.extra.client.mixins.json` は空のまま）。main から `net.minecraft.client.*` の参照なし（描画は src/extra/client の ExtraClient / RollingChairRenderer のみ）。', '',
             '## メンバー照合']
    checks = [
        ('net.fabricmc.fabric.api.event.player.UseBlockCallback', r'interact\('),
        ('net.minecraft.world.level.block.state.StateHolder', r'getProperties|getValue\('),
        ('net.minecraft.world.level.block.state.properties.Property', r'getName'),
        ('net.minecraft.core.DefaultedRegistry', r'getKey\(T\)'),
        ('net.minecraft.world.item.Item$Properties', r'component\(|stacksTo|setId|useBlockDescriptionPrefix'),
        ('net.minecraft.world.item.equipment.Equippable', r'builder\(net\.minecraft\.world\.entity\.EquipmentSlot\)'),
        ('net.minecraft.world.item.equipment.Equippable$Builder', r'setAsset\('),
        ('net.minecraft.world.item.equipment.EquipmentAssets', r'ROOT_ID'),
        ('net.minecraft.core.component.DataComponents', r' EQUIPPABLE;'),
        ('net.minecraft.world.entity.EquipmentSlot', r' (CHEST|HEAD);'),
        ('net.minecraft.world.entity.LivingEntity', r'getItemBySlot|addEffect\(net\.minecraft\.world\.effect\.MobEffectInstance\);|getLookAngle|isAlive'),
        ('net.minecraft.world.level.block.state.BlockBehaviour$Properties', r'friction\(|noLootTable|instabreak|noOcclusion'),
        ('net.minecraft.world.level.block.Block', r'getFriction'),
        ('net.minecraft.world.level.block.state.BlockBehaviour', r'useItemOn|useWithoutItem|attack\(|entityInside|updateShape|onPlace|void tick\(|canSurvive|getShape'),
        ('net.minecraft.world.InteractionResult', r'TRY_WITH_EMPTY_HAND|SUCCESS_SERVER'),
        ('net.minecraft.server.level.ServerPlayer', r'getLastClientInput|public net.minecraft.server.network.ServerGamePacketListenerImpl connection|sendSystemMessage\(net\.minecraft\.network\.chat\.Component, boolean\)|getKnownMovement'),
        ('net.minecraft.world.entity.Entity', r'getKnownMovement|resetFallDistance|setOnGround\(boolean\)|hurtMarked|getVehicleAttachmentPoint|getPassengerRidingPosition|getBlockStateOn\(\)|isSecondaryUseActive|getBbHeight|isPassenger|ejectPassengers|hasPassenger'),
        ('net.minecraft.world.entity.player.Input', r'boolean (forward|backward|left|right|jump|sprint)\(\)'),
        ('net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket', r'ClientboundPlayerRotationPacket\(float, boolean, float, boolean\)'),
        ('net.minecraft.network.protocol.game.ClientboundSoundPacket', r'ClientboundSoundPacket\(net\.minecraft\.core\.Holder'),
        ('net.minecraft.core.Registry', r'wrapAsHolder'),
        ('net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket', r'ClientboundSetTitlesAnimationPacket\(int, int, int\)'),
        ('net.minecraft.network.chat.ClickEvent$RunCommand', r'RunCommand\(java\.lang\.String\)'),
        ('net.minecraft.network.chat.HoverEvent$ShowText', r'ShowText\(net\.minecraft\.network\.chat\.Component\)'),
        ('net.minecraft.network.chat.Style', r'withClickEvent|withHoverEvent|withUnderlined|withColor\(net\.minecraft\.ChatFormatting\)'),
        ('net.minecraft.commands.Commands', r'trimOptionalPrefix'),
        ('net.minecraft.core.particles.DustParticleOptions', r'DustParticleOptions\(int, float\)'),
        ('net.minecraft.core.particles.ParticleTypes', r' (POOF|CLOUD|NOTE|ITEM_SLIME|HAPPY_VILLAGER|CRIT|ELECTRIC_SPARK);'),
        ('net.minecraft.world.effect.MobEffectInstance', r'MobEffectInstance\(net\.minecraft\.core\.Holder<net\.minecraft\.world\.effect\.MobEffect>, int, int, boolean, boolean\)'),
        ('net.minecraft.world.effect.MobEffects', r' (BLINDNESS|NAUSEA);'),
        ('net.minecraft.world.level.Level', r'getPlayerByUUID|getEntities\(net\.minecraft\.world\.entity\.Entity, net\.minecraft\.world\.phys\.AABB|getNearestPlayer\(double, double, double, double, boolean\)|getRandom'),
        ('net.minecraft.server.level.ServerLevel', r'sendParticles\(T, double, double, double, int, double, double, double, double\)|public java\.util\.List<net\.minecraft\.server\.level\.ServerPlayer> players\(\)'),
        ('net.minecraft.world.level.LevelHeightAccessor', r'getMinY|getMaxY'),
        ('net.minecraft.world.level.LevelReader', r'hasChunkAt\(net\.minecraft\.core\.BlockPos\)'),
        ('net.minecraft.core.Direction', r'getClockWise\(\)|getStepX|getStepZ'),
        ('net.minecraft.world.level.block.state.properties.IntegerProperty', r'create\('),
        ('net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile', r'getDefaultItem'),
        ('net.minecraft.world.entity.projectile.Projectile', r'spawnProjectileFromRotation'),
        ('net.minecraft.server.players.PlayerList', r'getPlayer\(java\.util\.UUID\)|getPlayers\(\)'),
        ('net.fabricmc.fabric.api.event.player.UseEntityCallback', r'interact\('),
        ('net.fabricmc.fabric.api.message.v1.ServerMessageEvents', r' CHAT_MESSAGE;'),
        ('net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents', r' DISCONNECT;'),
        ('net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents', r' SERVER_STOPPING;'),
        ('net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents', r' END_SERVER_TICK;'),
        ('net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback', r' EVENT;'),
        ('net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry', r'register\('),
        ('net.minecraft.client.renderer.entity.EntityRenderer', r'createRenderState|extractRenderState|submit\('),
        ('net.minecraft.client.renderer.item.ItemModelResolver', r'updateForNonLiving'),
        ('net.minecraft.client.renderer.entity.ThrownItemRenderer', r'ThrownItemRenderer\('),
    ]
    bad = 0
    for fq, pat in checks:
        blk = class_block(fq)
        if blk is None:
            lines.append(f'- `{fq}` → **クラスが apidump に無い**')
            bad += 1
            continue
        hits = [l for l in blk if re.search(pat, l)]
        if not hits:
            lines.append(f'- `{fq}` `{pat}` → **一致する行なし**')
            bad += 1
            continue
        for h in hits[:6]:
            name = fq.replace('net.minecraft.', '').replace('net.fabricmc.fabric.api.', '')
            lines.append(f'- `{name}` → `{short(h)}`')
    lines += ['', '## 26.2 の変更点（旧版の記憶と違うもの）',
              '- 装備: `Item.Properties#component(DataComponents.EQUIPPABLE, Equippable)` ＋ 装備モデルは `assets/<ns>/equipment/<id>.json`（`{"layers":{"humanoid":[{"texture":"meiwaku:<id>"}]}}`）と `textures/entity/equipment/humanoid/<id>.png`（EquipmentClientInfo$LayerType.HUMANOID）。',
              '- ブロックの描画層（半透明）はテクスチャのアルファから自動で決まる（BlockRenderLayerMap は 26.2 の Fabric API に無い。スライム床は半透明 PNG のみで対応）。',
              '- クリック可能なチャット: `ClickEvent.RunCommand(String)`（`Commands.trimOptionalPrefix` が先頭の / を任意扱い）。',
              '- プレイヤーの実際の動き: `ServerPlayer#getKnownMovement`（サーバー側の deltaMovement はクライアント任せで当てにならない）。',
              '', f'照合結果: NG {bad} 件']
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    open(OUT, 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
    print('imports checked:', len(ext), 'missing:', missing, 'member NG:', bad)
    sys.exit(1 if (missing or bad) else 0)


if __name__ == '__main__':
    main()
