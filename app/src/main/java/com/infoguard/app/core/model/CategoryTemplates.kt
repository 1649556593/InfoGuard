package com.infoguard.app.core.model

import com.infoguard.app.core.field.FieldGroup
import com.infoguard.app.core.field.FieldType

object CategoryTemplates {

    data class FieldDef(
        val key: String,
        val label: String,
        val type: FieldType = FieldType.TEXT,
        val options: List<String> = emptyList(),
        val priority: Int = 3,
        val group: FieldGroup = FieldGroup.META,
        val showInHeadline: Boolean = false
    )

    private val contract = listOf(
        FieldDef("partyA", "甲方", priority = 2, group = FieldGroup.PARTY),
        FieldDef("partyB", "乙方", priority = 2, group = FieldGroup.PARTY),
        FieldDef("address", "房屋地址", priority = 3, group = FieldGroup.META),
        FieldDef("startDate", "起租日", FieldType.DATE, priority = 2, group = FieldGroup.TIME),
        FieldDef(
            "endDate",
            "到期日",
            FieldType.DATE,
            priority = 1,
            group = FieldGroup.TIME,
            showInHeadline = true
        ),
        FieldDef(
            "rentAmount",
            "月租金",
            FieldType.MONEY,
            priority = 1,
            group = FieldGroup.MONEY,
            showInHeadline = true
        ),
        FieldDef("deposit", "押金", FieldType.MONEY, priority = 2, group = FieldGroup.MONEY),
        FieldDef(
            "paymentCycle",
            "付款周期",
            FieldType.ENUM,
            listOf("月付", "季付", "半年付", "年付", "押一付三", "其他"),
            priority = 2,
            group = FieldGroup.MONEY
        ),
        FieldDef("breachClause", "违约责任", priority = 3, group = FieldGroup.TERM),
        FieldDef("renewalClause", "续租条款", priority = 3, group = FieldGroup.TERM)
    )

    private val device = listOf(
        FieldDef("deviceName", "设备名称", priority = 1, group = FieldGroup.PARTY),
        FieldDef("model", "型号", priority = 2, group = FieldGroup.META),
        FieldDef("serialNumber", "序列号", priority = 2, group = FieldGroup.IDENTIFIER),
        FieldDef("purchaseDate", "购买日期", FieldType.DATE, priority = 2, group = FieldGroup.TIME),
        FieldDef("price", "价格", FieldType.MONEY, priority = 1, group = FieldGroup.MONEY),
        FieldDef(
            "warrantyEnd",
            "保修截止",
            FieldType.DATE,
            priority = 1,
            group = FieldGroup.TIME,
            showInHeadline = true
        ),
        FieldDef("purchaseChannel", "购买渠道", priority = 3, group = FieldGroup.META),
        FieldDef("invoiceNumber", "发票号", priority = 2, group = FieldGroup.IDENTIFIER),
        FieldDef("note", "备注", priority = 3, group = FieldGroup.META)
    )

    private val rights = listOf(
        FieldDef("rightType", "权益类型"),
        FieldDef("item", "适用商品/服务"),
        FieldDef("startDate", "生效日期", FieldType.DATE),
        FieldDef("endDate", "截止日期", FieldType.DATE),
        FieldDef("conditions", "使用条件"),
        FieldDef("orderNumber", "订单号"),
        FieldDef("contact", "客服/渠道")
    )

    private val notice = listOf(
        FieldDef("issuer", "发布单位", priority = 2, group = FieldGroup.PARTY),
        FieldDef("noticeDate", "发布日期", FieldType.DATE, priority = 2, group = FieldGroup.TIME),
        FieldDef(
            "deadline",
            "截止日期",
            FieldType.DATE,
            priority = 1,
            group = FieldGroup.TIME,
            showInHeadline = true
        ),
        FieldDef("method", "报名/提交方式", priority = 2, group = FieldGroup.META),
        FieldDef("place", "地点", priority = 2, group = FieldGroup.META),
        FieldDef("contact", "联系人", priority = 3, group = FieldGroup.PARTY),
        FieldDef("link", "链接", priority = 3, group = FieldGroup.IDENTIFIER)
    )

    private val id = listOf(
        FieldDef(
            "idType",
            "证件类型",
            FieldType.ENUM,
            listOf("身份证", "护照", "驾驶证", "学生证", "其他"),
            priority = 2,
            group = FieldGroup.META
        ),
        FieldDef("name", "姓名", priority = 2, group = FieldGroup.PARTY),
        FieldDef("idNumber", "证件号", priority = 1, group = FieldGroup.IDENTIFIER),
        FieldDef("issuer", "签发机关", priority = 2, group = FieldGroup.PARTY),
        FieldDef("validFrom", "有效期起", FieldType.DATE, priority = 2, group = FieldGroup.TIME),
        FieldDef(
            "validTo",
            "有效期止",
            FieldType.DATE,
            priority = 1,
            group = FieldGroup.TIME,
            showInHeadline = true
        ),
        FieldDef("address", "地址", priority = 3, group = FieldGroup.META)
    )

    private val finance = listOf(
        FieldDef("amount", "金额", FieldType.MONEY, priority = 1, group = FieldGroup.MONEY),
        FieldDef("date", "日期", FieldType.DATE, priority = 1, group = FieldGroup.TIME),
        FieldDef("invoiceNumber", "发票号", priority = 2, group = FieldGroup.IDENTIFIER),
        FieldDef("payer", "付款方", priority = 2, group = FieldGroup.PARTY),
        FieldDef("payee", "收款方", priority = 2, group = FieldGroup.PARTY),
        FieldDef("purpose", "项目/用途", priority = 3, group = FieldGroup.META),
        FieldDef("tax", "税额", FieldType.MONEY, priority = 2, group = FieldGroup.MONEY),
        FieldDef(
            "paymentMethod",
            "支付方式",
            FieldType.ENUM,
            listOf("微信", "支付宝", "银行卡", "现金", "其他"),
            priority = 3,
            group = FieldGroup.META
        )
    )

    private val study = listOf(
        FieldDef("courseName", "课程/资料名", priority = 2, group = FieldGroup.PARTY),
        FieldDef("semester", "学期", priority = 2, group = FieldGroup.META),
        FieldDef("teacher", "教师", priority = 2, group = FieldGroup.PARTY),
        FieldDef("topic", "章节/主题", priority = 2, group = FieldGroup.META),
        FieldDef(
            "examDate",
            "考试日期",
            FieldType.DATE,
            priority = 1,
            group = FieldGroup.TIME,
            showInHeadline = true
        ),
        FieldDef("score", "成绩", priority = 2, group = FieldGroup.META),
        FieldDef("materialLocation", "资料位置", priority = 3, group = FieldGroup.META),
        FieldDef("note", "备注", priority = 3, group = FieldGroup.META)
    )

    private val other = listOf(
        FieldDef("subject", "事项", priority = 2, group = FieldGroup.META),
        FieldDef("date", "时间", FieldType.DATE, priority = 1, group = FieldGroup.TIME),
        FieldDef("place", "地点", priority = 2, group = FieldGroup.META),
        FieldDef("people", "相关人", priority = 2, group = FieldGroup.PARTY),
        FieldDef("nextAction", "下一步", priority = 3, group = FieldGroup.META),
        FieldDef("note", "备注", priority = 3, group = FieldGroup.META)
    )

    private val byCategory = mapOf(
        ArchiveCategories.CONTRACT to contract,
        ArchiveCategories.DEVICE to device,
        ArchiveCategories.RIGHTS to rights,
        ArchiveCategories.NOTICE to notice,
        ArchiveCategories.ID to id,
        ArchiveCategories.FINANCE to finance,
        ArchiveCategories.STUDY to study,
        ArchiveCategories.OTHER to other
    )

    val allKnownKeys: Set<String> =
        byCategory.values.flatten().map { it.key }.toSet()

    fun fields(category: String?): List<FieldDef> =
        byCategory[category] ?: other
}
