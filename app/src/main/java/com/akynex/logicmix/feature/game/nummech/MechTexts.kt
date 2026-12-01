package com.akynex.logicmix.feature.game.nummech

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.akynex.logicmix.R
import com.akynex.logicmix.domain.game.nummech.BalanceScalesDef
import com.akynex.logicmix.domain.game.nummech.BridgeDef
import com.akynex.logicmix.domain.game.nummech.CounterfeitDef
import com.akynex.logicmix.domain.game.nummech.HashiDef
import com.akynex.logicmix.domain.game.nummech.HashiReject
import com.akynex.logicmix.domain.game.nummech.HintAdvice
import com.akynex.logicmix.domain.game.nummech.HintKey
import com.akynex.logicmix.domain.game.nummech.HourglassDef
import com.akynex.logicmix.domain.game.nummech.CryptDef
import com.akynex.logicmix.domain.game.nummech.KakuroDef
import com.akynex.logicmix.domain.game.nummech.MagicDef
import com.akynex.logicmix.domain.game.nummech.PyramidDef
import com.akynex.logicmix.domain.game.nummech.MazeDef
import com.akynex.logicmix.domain.game.nummech.MazeKind
import com.akynex.logicmix.domain.game.nummech.MazeReject
import com.akynex.logicmix.domain.game.nummech.PuzzleDefinition
import com.akynex.logicmix.domain.game.nummech.WaterJugsDef

private fun hintRes(k: HintKey): Int = when (k) {
    HintKey.HW_1 -> R.string.nm_h_hw_1
    HintKey.HW_2_FORCED -> R.string.nm_h_hw_2_forced
    HintKey.HW_2_GENERIC -> R.string.nm_h_hw_2_generic
    HintKey.HW_3_ADD -> R.string.nm_h_hw_3_add
    HintKey.HW_WRONG_1 -> R.string.nm_h_hw_wrong_1
    HintKey.HW_WRONG_3 -> R.string.nm_h_hw_wrong_3
    HintKey.MZ_1_SUM -> R.string.nm_h_mz_1_sum
    HintKey.MZ_1_INC -> R.string.nm_h_mz_1_inc
    HintKey.MZ_1_EVEN -> R.string.nm_h_mz_1_even
    HintKey.MZ_1_ODD -> R.string.nm_h_mz_1_odd
    HintKey.MZ_1_MULT -> R.string.nm_h_mz_1_mult
    HintKey.MZ_1_ARITH -> R.string.nm_h_mz_1_arith
    HintKey.MZ_2 -> R.string.nm_h_mz_2
    HintKey.MZ_3 -> R.string.nm_h_mz_3
    HintKey.MZ_DEAD -> R.string.nm_h_mz_dead
    HintKey.WJ_1 -> R.string.nm_h_wj_1
    HintKey.WJ_2 -> R.string.nm_h_wj_2
    HintKey.WJ_3_POUR -> R.string.nm_h_wj_3_pour
    HintKey.WJ_3_FILL -> R.string.nm_h_wj_3_fill
    HintKey.WJ_3_EMPTY -> R.string.nm_h_wj_3_empty
    HintKey.WJ_DEAD -> R.string.nm_h_wj_dead
    HintKey.BS_1_EQ -> R.string.nm_h_bs_1_eq
    HintKey.BS_1_SUBSET -> R.string.nm_h_bs_1_subset
    HintKey.BS_1_ALL -> R.string.nm_h_bs_1_all
    HintKey.BS_1_MIN -> R.string.nm_h_bs_1_min
    HintKey.BS_1_HIDDEN -> R.string.nm_h_bs_1_hidden
    HintKey.BS_2_LEFT -> R.string.nm_h_bs_2_left
    HintKey.BS_2_RIGHT -> R.string.nm_h_bs_2_right
    HintKey.BS_2_ALL -> R.string.nm_h_bs_2_all
    HintKey.BS_2_MANY -> R.string.nm_h_bs_2_many
    HintKey.BS_2_HIDDEN -> R.string.nm_h_bs_2_hidden
    HintKey.BS_3_LEFT -> R.string.nm_h_bs_3_left
    HintKey.BS_3_RIGHT -> R.string.nm_h_bs_3_right
    HintKey.BS_DEAD -> R.string.nm_h_bs_dead
    HintKey.CC_1 -> R.string.nm_h_cc_1
    HintKey.CC_2 -> R.string.nm_h_cc_2
    HintKey.CC_2_ONE -> R.string.nm_h_cc_2_one
    HintKey.CC_3_WEIGH -> R.string.nm_h_cc_3_weigh
    HintKey.CC_3_ACCUSE -> R.string.nm_h_cc_3_accuse
    HintKey.CC_DEAD -> R.string.nm_h_cc_dead
    HintKey.HG_1 -> R.string.nm_h_hg_1
    HintKey.HG_2 -> R.string.nm_h_hg_2
    HintKey.HG_3_FLIP -> R.string.nm_h_hg_3_flip
    HintKey.HG_3_ADVANCE -> R.string.nm_h_hg_3_advance
    HintKey.HG_DEAD -> R.string.nm_h_hg_dead
    HintKey.BT_1 -> R.string.nm_h_bt_1
    HintKey.BT_2 -> R.string.nm_h_bt_2
    HintKey.BT_3_GO_PAIR -> R.string.nm_h_bt_3_go_pair
    HintKey.BT_3_GO_ONE -> R.string.nm_h_bt_3_go_one
    HintKey.BT_3_BACK_ONE -> R.string.nm_h_bt_3_back_one
    HintKey.BT_3_BACK_PAIR -> R.string.nm_h_bt_3_back_pair
    HintKey.BT_DEAD -> R.string.nm_h_bt_dead
    HintKey.MS_1 -> R.string.nm_h_ms_1
    HintKey.MS_2 -> R.string.nm_h_ms_2
    HintKey.MS_3_LINE -> R.string.nm_h_ms_3_line
    HintKey.MS_3_PARTIAL -> R.string.nm_h_ms_3_partial
    HintKey.MS_DEAD -> R.string.nm_h_ms_dead
    HintKey.PY_1 -> R.string.nm_h_py_1
    HintKey.PY_2 -> R.string.nm_h_py_2
    HintKey.PY_3_TOP -> R.string.nm_h_py_3_top
    HintKey.PY_3_BOTTOM -> R.string.nm_h_py_3_bottom
    HintKey.PY_3_TRY -> R.string.nm_h_py_3_try
    HintKey.PY_DEAD -> R.string.nm_h_py_dead
    HintKey.KK_1 -> R.string.nm_h_kk_1
    HintKey.KK_2 -> R.string.nm_h_kk_2
    HintKey.KK_3_SINGLE -> R.string.nm_h_kk_3_single
    HintKey.KK_3_COMBO -> R.string.nm_h_kk_3_combo
    HintKey.KK_3_FEW -> R.string.nm_h_kk_3_few
    HintKey.KK_DUP -> R.string.nm_h_kk_dup
    HintKey.KK_DEAD -> R.string.nm_h_kk_dead
    HintKey.CA_1 -> R.string.nm_h_ca_1
    HintKey.CA_2 -> R.string.nm_h_ca_2
    HintKey.CA_3_COLUMN -> R.string.nm_h_ca_3_column
    HintKey.CA_3_CARRY -> R.string.nm_h_ca_3_carry
    HintKey.CA_DEAD -> R.string.nm_h_ca_dead
}

@Composable
internal fun hintText(a: HintAdvice): String = stringResource(hintRes(a.key), *a.args.toTypedArray())

internal fun hashiRejectRes(r: HashiReject): Int = when (r) {
    HashiReject.NOT_ALIGNED -> R.string.nm_hw_err_line
    HashiReject.ADJACENT -> R.string.nm_hw_err_adjacent
    HashiReject.BLOCKED -> R.string.nm_hw_err_block
    HashiReject.CROSSING -> R.string.nm_hw_err_cross
}

internal fun mazeRejectRes(r: MazeReject): Int = when (r) {
    MazeReject.NOT_ADJACENT -> R.string.nm_mz_err_adjacent
    MazeReject.DIAGONAL -> R.string.nm_mz_err_diagonal
    MazeReject.WALL -> R.string.nm_mz_err_wall
    MazeReject.VISITED -> R.string.nm_mz_err_visited
    MazeReject.OVER_TARGET -> R.string.nm_mz_err_over
    MazeReject.WRONG_SUM -> R.string.nm_mz_err_finish_sum
    MazeReject.NOT_INCREASING -> R.string.nm_mz_err_inc
    MazeReject.PARITY -> R.string.nm_mz_err_parity
    MazeReject.NOT_MULTIPLE -> R.string.nm_mz_err_mult
    MazeReject.ARITH -> R.string.nm_mz_err_arith
}

/** Full rules text of the task's mechanic ("How to play"); the Number Maze text follows the rules of this concrete maze kind. */
@Composable
internal fun howToText(def: PuzzleDefinition): String {
    val buttons = stringResource(R.string.nm_howto_buttons)
    val body = when (def) {
        is HashiDef -> stringResource(R.string.nm_howto_hw)
        is MazeDef -> {
            val steps = buildList {
                add(stringResource(R.string.nm_mz_h_start))
                add(stringResource(R.string.nm_mz_h_tap))
                add(stringResource(R.string.nm_mz_h_orth))
                add(stringResource(when (def.kind) {
                    MazeKind.SUM -> R.string.nm_mz_h_rule_sum; MazeKind.INC -> R.string.nm_mz_h_rule_inc; MazeKind.PARITY -> R.string.nm_mz_h_rule_parity
                    MazeKind.MULT -> R.string.nm_mz_h_rule_mult; MazeKind.ARITH -> R.string.nm_mz_h_rule_arith
                }, *when (def.kind) { MazeKind.ARITH -> arrayOf<Any>(def.startValue); else -> emptyArray() }))
                add(stringResource(R.string.nm_mz_h_nodup))
                add(stringResource(when (def.kind) { MazeKind.SUM -> R.string.nm_mz_h_end_sum; MazeKind.ARITH -> R.string.nm_mz_h_end_arith; else -> R.string.nm_mz_h_end_other }, *when (def.kind) { MazeKind.SUM, MazeKind.ARITH -> arrayOf<Any>(def.target); else -> emptyArray() }))
                add(stringResource(R.string.nm_mz_h_startfinish))
                add(stringResource(R.string.nm_mz_h_undo))
            }
            steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
        }
        is WaterJugsDef -> stringResource(R.string.nm_howto_wj)
        is BalanceScalesDef -> stringResource(R.string.nm_howto_bs)
        is CounterfeitDef -> stringResource(R.string.nm_howto_cc)
        is HourglassDef -> stringResource(R.string.nm_howto_hg)
        is BridgeDef -> stringResource(R.string.nm_howto_bt)
        is MagicDef -> stringResource(R.string.nm_howto_ms, def.n * def.n)
        is PyramidDef -> stringResource(R.string.nm_howto_py)
        is KakuroDef -> stringResource(R.string.nm_howto_kk)
        is CryptDef -> stringResource(R.string.nm_howto_ca) + if (def.leading.isNotEmpty()) "\n" + stringResource(R.string.nm_ca_lead_note) else ""
        else -> ""
    }
    return if (body.isEmpty()) buttons else "$body\n\n$buttons"
}
