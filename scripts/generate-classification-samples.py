from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

out = Path(r"D:\InfoGuard\app\src\main\assets\samples")
out.mkdir(parents=True, exist_ok=True)

font_title = ImageFont.truetype(r"C:\Windows\Fonts\msyhbd.ttc", 38)
font_body = ImageFont.truetype(r"C:\Windows\Fonts\msyh.ttc", 26)

samples = {
    "device.png": (
        "设备购买凭证",
        [
            "设备名称：荣耀 400 Pro",
            "设备型号：DNP-AN00",
            "序列号：SN123456789012",
            "购买日期：2026年11月20日",
            "购买渠道：官方商城",
            "订单号：202611200001",
            "备注：保留开箱录像与电子发票",
        ],
    ),
    "rights.png": (
        "价保与退换货权益说明",
        [
            "商品：无线降噪耳机",
            "价保期限：签收后 30 天",
            "退换货期限：7 天无理由",
            "碎屏险：一年",
            "售后承诺：以换代修",
            "权益说明：价保期内降价可申请补差",
        ],
    ),
    "notice.png": (
        "关于举办第十六届软件创新大赛的通知",
        [
            "报名截止时间：2026年12月15日 23:00",
            "提交材料：报名表、项目计划书",
            "提交方式：邮件发送至指定邮箱",
            "竞赛安排：12月19日现场答辩",
            "参赛对象：在校本科生、研究生",
            "请各团队按时提交材料",
        ],
    ),
    "id.png": (
        "居民身份证",
        [
            "姓名：李某某",
            "性别：男",
            "民族：汉",
            "公民身份号码：110101199001011234",
            "住址：湖南省长沙市岳麓区",
            "有效期至：2028年12月31日",
        ],
    ),
    "finance.png": (
        "增值税电子普通发票",
        [
            "发票代码：043002100311",
            "发票号码：12345678",
            "购买方：某某大学",
            "项目：技术服务费",
            "价税合计：3000.00 元",
            "税号：1234567890",
            "开票日期：2026年11月20日",
        ],
    ),
    "study.png": (
        "课程学习资料",
        [
            "第三章 学习方法",
            "学分要求：2 学分",
            "论文写作规范",
            "培训安排：每周三晚",
            "学习笔记：重点章节",
            "结课考核：提交课程论文",
        ],
    ),
    "other.png": (
        "周末计划",
        [
            "今天天气不错，晚上去吃火锅。",
            "下午看电影，晚上散步。",
            "顺便买点水果和零食。",
        ],
    ),
}

for name, (title, lines) in samples.items():
    image = Image.new("RGB", (1240, 1754), "white")
    draw = ImageDraw.Draw(image)
    draw.text((360, 150), title, fill="black", font=font_title)
    y = 320
    for line in lines:
        draw.text((110, y), line, fill="black", font=font_body)
        y += 90
    path = out / name
    image.save(path, "PNG")
    print("saved", path)
