package com.picoplay.ppvphoto.data

import com.picoplay.ppvphoto.model.Lang
import java.text.Normalizer

/**
 * Danh sách gợi ý Project và cây 2 cấp Công đoạn (Stage).
 * Chữ in lên ảnh luôn là tiếng Anh nhờ hàm stageForPhoto().
 */

data class BilingualPair(val en: String, val vi: String)

data class StageNode(
    val name: BilingualPair,
    val kids: List<BilingualPair>
)

object Suggestions {
    const val STAGE_SEP = " - "
    val STAGE_SPLIT = Regex("\\s+-\\s*")

    val STAGE_TREE: List<StageNode> = listOf(
        StageNode(
            name = BilingualPair("GRC", "Xi măng"),
            kids = listOf(
                BilingualPair("Carving Coat", "Đắp lớp phủ"),
                BilingualPair("Mesh Assembly", "Bắn Lưới"),
                BilingualPair("Scratch Coat", "Đắp vữa"),
                BilingualPair("Touch up", "Dặm lại"),
                BilingualPair("Sanding", "Mài")
            )
        ),
        StageNode(
            name = BilingualPair("FRP", "Nhựa"),
            kids = listOf(
                BilingualPair("Master", "Mẫu"),
                BilingualPair("Silicone Moulding", "Khuôn silicon"),
                BilingualPair("Moulding", "Khuôn nhựa"),
                BilingualPair("Casting", "Đổ nhựa"),
                BilingualPair("Assembly", "Lắp ráp"),
                BilingualPair("Grinding", "Mài"),
                BilingualPair("Touch up", "Dặm")
            )
        ),
        StageNode(
            name = BilingualPair("Steel", "Thép"),
            kids = listOf(
                BilingualPair("Cutting", "Cắt"),
                BilingualPair("Tack Welding", "Hàn Đính"),
                BilingualPair("Welding", "Hàn chết"),
                BilingualPair("Cleaning", "Vệ sinh"),
                BilingualPair("Install", "Lắp đặt"),
                BilingualPair("Assembly", "Lắp ráp")
            )
        ),
        StageNode(
            name = BilingualPair("Joinery", "Mộc"),
            kids = listOf(
                BilingualPair("Cutting", "Xẻ gỗ"),
                BilingualPair("Assembly", "Lắp ráp"),
                BilingualPair("Grinding", "Mài"),
                BilingualPair("Apply Laminate", "Dán Laminate")
            )
        ),
        StageNode(
            name = BilingualPair("CNC", "CNC"),
            kids = listOf(
                BilingualPair("Cutting", "Phay"),
                BilingualPair("Programming", "Làm trình")
            )
        ),
        StageNode(
            name = BilingualPair("Painting", "Sơn"),
            kids = listOf(
                BilingualPair("Primer", "Sơn lót"),
                BilingualPair("Top coat", "Sơn hoàn thiện")
            )
        ),
        StageNode(
            name = BilingualPair("Primer", "Sơn lót"),
            kids = listOf(
                BilingualPair("Package", "Khung hàng"),
                BilingualPair("Item", "Sản Phẩm")
            )
        ),
        StageNode(
            name = BilingualPair("Forklift", "Xe nâng"),
            kids = listOf(
                BilingualPair("Install", "Lắp đặt"),
                BilingualPair("Wrapping", "Bọc hàng"),
                BilingualPair("Load into the frame", "Đóng hàng vào khung"),
                BilingualPair("Loading container", "Đóng khung vào container"),
                BilingualPair("Transportation", "Vận chuyển hàng"),
                BilingualPair("Attach wood to the frame", "Bắn gỗ vào khung")
            )
        )
    )

    val PROJECT_SUGGESTIONS: List<String> = listOf(
        "SEV656",
        "SEV657",
        "SEV656,657",
        "VRL562",
        "SEV655",
        "SEV658",
        "SEV659",
        "SEV660"
    )

    private val TEAM_AUTO_STAGE: Map<String, String> = mapOf(
        "nhuan" to "Forklift"
    )

    private val DIACRITICS_REGEX = Regex("[\\u0300-\\u036f]")

    fun stageText(pair: BilingualPair, lang: Lang): String =
        if (lang == Lang.VI) pair.vi else pair.en

    private fun sameText(pair: BilingualPair, lowerVal: String): Boolean =
        lowerVal == pair.en.lowercase() || lowerVal == pair.vi.lowercase()

    fun findStageNode(value: String): StageNode? {
        val low = value.lowercase()
        return STAGE_TREE.firstOrNull { sameText(it.name, low) }
    }

    /**
     * Chữ in lên ảnh luôn là tiếng Anh, dạng "GRC - Mesh Assembly".
     * Phần nào khớp gợi ý thì đổi về tiếng Anh; chữ người dùng tự gõ thì giữ nguyên.
     */
    fun stageForPhoto(value: String): String {
        val parts = value.split(STAGE_SPLIT).map { it.trim() }.toMutableList()
        if (parts.size > 1 && parts.last().isEmpty()) {
            parts.removeAt(parts.lastIndex)
        }
        val first = parts.firstOrNull() ?: return value
        val node = findStageNode(first) ?: return value
        parts[0] = node.name.en
        if (parts.size > 1) {
            val kid = node.kids.firstOrNull { sameText(it, parts[1].lowercase()) }
            if (kid != null) parts[1] = kid.en
        }
        return parts.joinToString(STAGE_SEP)
    }

    /**
     * Đổi giá trị công đoạn (nếu khớp gợi ý) sang ngôn ngữ giao diện hiện tại.
     */
    fun translateStage(value: String, lang: Lang): String {
        val parts = value.split(STAGE_SPLIT).map { it.trim() }.toMutableList()
        val first = parts.firstOrNull() ?: return value
        val node = findStageNode(first) ?: return value
        parts[0] = stageText(node.name, lang)
        if (parts.size > 1) {
            val kid = node.kids.firstOrNull { sameText(it, parts[1].lowercase()) }
            if (kid != null) parts[1] = stageText(kid, lang)
        }
        return parts.joinToString(STAGE_SEP)
    }

    private fun normKey(v: String): String {
        val normalized = Normalizer.normalize(v.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(normalized, "").replace("đ", "d")
    }

    /**
     * Quy tắc tự điền: Tên tổ trưởng là "Nhuần" (không phân biệt hoa/thường, có hay không dấu)
     * thì Công đoạn tự đặt thành "Xe nâng" / "Forklift" (giữ nguyên mục con nếu đã thuộc Xe nâng).
     */
    fun resolveTeamAutoStage(
        teamValue: String,
        currentStageValue: String,
        lang: Lang
    ): String? {
        val stageEn = TEAM_AUTO_STAGE[normKey(teamValue)] ?: return null
        val node = STAGE_TREE.firstOrNull { it.name.en == stageEn } ?: return null
        val currentRoot = currentStageValue.split(STAGE_SPLIT).firstOrNull()?.trim().orEmpty()
        if (findStageNode(currentRoot) == node) return null
        return stageText(node.name, lang)
    }
}
