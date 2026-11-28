package com.infoguard.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArchiveCategoriesTest {

    @Test
    fun classifiesContract() {
        val text = "房屋租赁合同 甲方：李某某 乙方：王某某 租期一年 押金3000元"
        assertEquals(ArchiveCategories.CONTRACT, ArchiveCategories.classify(text))
    }

    @Test
    fun classifiesDeviceWarranty() {
        val text = "保修卡 设备型号 X100 序列号 SN123456 购买凭证 开箱录像"
        assertEquals(ArchiveCategories.DEVICE, ArchiveCategories.classify(text))
    }

    @Test
    fun classifiesNotice() {
        val text = "关于举办竞赛的通知 报名截止 2026年12月15日 提交材料"
        assertEquals(ArchiveCategories.NOTICE, ArchiveCategories.classify(text))
    }

    @Test
    fun classifiesFinance() {
        val text = "增值税发票 发票代码 123456 金额 3000 元 税号"
        assertEquals(ArchiveCategories.FINANCE, ArchiveCategories.classify(text))
    }

    @Test
    fun classifiesRights() {
        val text = "价保申请 退换货期限 保险理赔 售后服务"
        assertEquals(ArchiveCategories.RIGHTS, ArchiveCategories.classify(text))
    }

    @Test
    fun classifiesIdDocument() {
        val text = "居民身份证 姓名 李某某 有效期至 2028年12月31日"
        assertEquals(ArchiveCategories.ID, ArchiveCategories.classify(text))
    }

    @Test
    fun classifiesStudyMaterial() {
        val text = "课程学习资料 学分要求 论文写作 培训安排"
        assertEquals(ArchiveCategories.STUDY, ArchiveCategories.classify(text))
    }

    @Test
    fun fallsBackToOtherForUnrelatedText() {
        val text = "今天天气不错，晚上吃什么？"
        assertEquals(ArchiveCategories.OTHER, ArchiveCategories.classify(text))
    }
}
