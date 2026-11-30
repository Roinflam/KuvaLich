package pers.roinflam.kuvalich.mc112.entity;

// 1.20.1 的生成原因，常量照抄。1.12.2 不告诉实体自己是怎么来的：刷怪笼以外的自然刷怪一律记成 NATURAL，
// 蛋、指令这类来源原版不会传进来，要靠放实体的那一方自己记
public enum MobSpawnType {
    NATURAL,
    CHUNK_GENERATION,
    SPAWNER,
    STRUCTURE,
    BREEDING,
    MOB_SUMMONED,
    JOCKEY,
    EVENT,
    CONVERSION,
    REINFORCEMENT,
    TRIGGERED,
    BUCKET,
    SPAWN_EGG,
    COMMAND,
    DISPENSER,
    PATROL
}
