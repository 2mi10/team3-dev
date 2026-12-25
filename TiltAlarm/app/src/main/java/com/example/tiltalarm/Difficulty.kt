package com.example.tiltalarm

/** 難易度ごとのパラメータ。ここを書き換えるだけでゲームバランスを調整できます。 */
enum class Difficulty(
    val label: String,
    val pathWidthRatio: Float,     // 画面幅に対する通路（1マス）の幅
    val timeLimitSeconds: Int,     // 制限時間（秒）
    val sensitivity: Float,        // 傾き → 加速度の倍率（マス/秒² / 全傾き）
    val resetOnWall: Boolean,      // 壁に触れたらスタートへ戻すか
    val regenerateOnFail: Boolean  // 壁接触時にコースを作り直すか
) {
    EASY("うとうと（初級）", 0.25f, 60, 15f, resetOnWall = false, regenerateOnFail = false),
    NORMAL("すっきり（中級）", 0.18f, 40, 22f, resetOnWall = true, regenerateOnFail = false),
    HELL("絶対起きる（鬼）", 0.12f, 25, 30f, resetOnWall = true, regenerateOnFail = true);

    companion object {
        fun fromName(name: String?): Difficulty =
            values().firstOrNull { it.name == name } ?: NORMAL
    }
}
