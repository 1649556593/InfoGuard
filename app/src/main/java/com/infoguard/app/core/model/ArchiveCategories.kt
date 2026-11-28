package com.infoguard.app.core.model

object ArchiveCategories {

    const val CONTRACT = "合同"
    const val DEVICE = "设备"
    const val RIGHTS = "权益"
    const val NOTICE = "通知"
    const val ID = "证件"
    const val FINANCE = "财务"
    const val STUDY = "学习"
    const val OTHER = "其他"

    val all = listOf(CONTRACT, DEVICE, RIGHTS, NOTICE, ID, FINANCE, STUDY, OTHER)

    fun fromDocType(docType: DocType): String = when (docType) {
        DocType.CONTRACT -> CONTRACT
        DocType.DEVICE -> DEVICE
        DocType.NOTICE -> NOTICE
        DocType.ID -> ID
        DocType.OTHER -> OTHER
    }

    fun classify(text: String, docType: DocType? = null): String {
        val scores = mutableMapOf<String, Int>()

        fun add(category: String, vararg keywords: Pair<String, Int>) {
            keywords.forEach { (word, score) ->
                if (text.contains(word)) {
                    scores[category] = (scores[category] ?: 0) + score
                }
            }
        }

        add(
            CONTRACT,
            "合同" to 3, "租赁" to 2, "甲方" to 2, "乙方" to 2,
            "租期" to 2, "押金" to 2, "房租" to 2
        )
        add(
            DEVICE,
            "设备" to 3, "型号" to 2, "序列号" to 2, "开箱" to 2, "购买凭证" to 3
        )
        add(
            RIGHTS,
            "退换货" to 3, "价保" to 3, "保险" to 3, "售后" to 2, "权益" to 2,
            "保修" to 2, "赔付" to 2
        )
        add(
            NOTICE,
            "通知" to 3, "公告" to 3, "报名" to 2, "截止" to 2, "材料" to 2,
            "提交" to 2, "竞赛" to 2
        )
        add(
            STUDY,
            "学习" to 2, "课程" to 2, "学分" to 2, "论文" to 2, "培训" to 2
        )
        add(
            ID,
            "身份证" to 3, "护照" to 3, "驾驶证" to 3, "证件" to 2, "证书" to 2
        )
        add(
            FINANCE,
            "发票" to 3, "收据" to 3, "账单" to 2, "银行" to 2, "税号" to 2
        )

        val best = scores.maxByOrNull { it.value }
        return if (best != null && best.value >= 3) {
            best.key
        } else {
            docType?.let { fromDocType(it) } ?: OTHER
        }
    }
}
