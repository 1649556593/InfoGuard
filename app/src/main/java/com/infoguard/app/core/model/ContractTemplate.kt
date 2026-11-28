package com.infoguard.app.core.model

object ContractTemplate {

    data class FieldDef(val key: String, val label: String)

    val fields: List<FieldDef> = listOf(
        FieldDef("partyA", "甲方"),
        FieldDef("partyB", "乙方"),
        FieldDef("address", "房屋地址"),
        FieldDef("startDate", "起租日"),
        FieldDef("endDate", "到期日"),
        FieldDef("rentAmount", "月租金"),
        FieldDef("deposit", "押金"),
        FieldDef("paymentCycle", "付款周期"),
        FieldDef("breachClause", "违约责任"),
        FieldDef("renewalClause", "续租条款")
    )
}
