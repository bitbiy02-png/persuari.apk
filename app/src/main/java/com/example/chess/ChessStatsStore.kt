package com.example.chess

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Isolated local persistence for Lunari Chess Arena statistics and match history.
 * Uses SharedPreferences JSON so existing Room tables (journals, notes, media) are untouched.
 */
object ChessStatsStore {
    private const val PREFS_NAME = "persuari_lunari_chess_stats"
    private const val KEY_SUMMARY = "summary_json"
    private const val MAX_HISTORY = 50

    fun loadSummary(context: Context): ChessStatsSummary {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SUMMARY, null) ?: return ChessStatsSummary()
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("recentMatches") ?: JSONArray()
            val matches = buildList {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    add(
                        ChessMatchRecord(
                            id = m.optString("id"),
                            timestampMillis = m.optLong("timestampMillis"),
                            difficulty = ChessDifficulty.fromId(m.optString("difficulty")),
                            playerColor = if (m.optString("playerColor") == "BLACK") PieceColor.BLACK else PieceColor.WHITE,
                            result = when (m.optString("result")) {
                                "WIN" -> ChessMatchResult.WIN
                                "LOSS" -> ChessMatchResult.LOSS
                                else -> ChessMatchResult.DRAW
                            },
                            totalMoves = m.optInt("totalMoves"),
                            durationSeconds = m.optInt("durationSeconds"),
                            accuracyPercent = m.optInt("accuracyPercent", 80),
                            bestMoveCount = m.optInt("bestMoveCount"),
                            mistakeCount = m.optInt("mistakeCount"),
                            endReason = m.optString("endReason")
                        )
                    )
                }
            }
            ChessStatsSummary(
                wins = obj.optInt("wins"),
                losses = obj.optInt("losses"),
                draws = obj.optInt("draws"),
                currentStreak = obj.optInt("currentStreak"),
                bestStreak = obj.optInt("bestStreak"),
                totalGames = obj.optInt("totalGames"),
                recentMatches = matches
            )
        }.getOrDefault(ChessStatsSummary())
    }

    fun recordMatch(context: Context, record: ChessMatchRecord): ChessStatsSummary {
        val current = loadSummary(context)
        val wins = current.wins + if (record.result == ChessMatchResult.WIN) 1 else 0
        val losses = current.losses + if (record.result == ChessMatchResult.LOSS) 1 else 0
        val draws = current.draws + if (record.result == ChessMatchResult.DRAW) 1 else 0
        val currentStreak = when (record.result) {
            ChessMatchResult.WIN -> current.currentStreak + 1
            ChessMatchResult.LOSS -> 0
            ChessMatchResult.DRAW -> current.currentStreak
        }
        val bestStreak = maxOf(current.bestStreak, currentStreak)
        val updated = ChessStatsSummary(
            wins = wins,
            losses = losses,
            draws = draws,
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            totalGames = current.totalGames + 1,
            recentMatches = (listOf(record) + current.recentMatches).take(MAX_HISTORY)
        )
        saveSummary(context, updated)
        return updated
    }

    fun clearHistory(context: Context): ChessStatsSummary {
        val empty = ChessStatsSummary()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SUMMARY)
            .apply()
        return empty
    }

    private fun saveSummary(context: Context, summary: ChessStatsSummary) {
        val arr = JSONArray()
        summary.recentMatches.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("timestampMillis", r.timestampMillis)
                    put("difficulty", r.difficulty.id)
                    put("playerColor", r.playerColor.name)
                    put("result", r.result.name)
                    put("totalMoves", r.totalMoves)
                    put("durationSeconds", r.durationSeconds)
                    put("accuracyPercent", r.accuracyPercent)
                    put("bestMoveCount", r.bestMoveCount)
                    put("mistakeCount", r.mistakeCount)
                    put("endReason", r.endReason)
                }
            )
        }
        val root = JSONObject().apply {
            put("wins", summary.wins)
            put("losses", summary.losses)
            put("draws", summary.draws)
            put("currentStreak", summary.currentStreak)
            put("bestStreak", summary.bestStreak)
            put("totalGames", summary.totalGames)
            put("recentMatches", arr)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SUMMARY, root.toString())
            .apply()
    }
}
