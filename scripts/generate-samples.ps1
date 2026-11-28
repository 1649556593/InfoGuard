$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$outDir = 'D:\InfoGuard\samples\contracts'
New-Item -ItemType Directory -Force $outDir | Out-Null

$contracts = @(
    @{ a='李某某'; b='王某某'; start='2026年12月1日';  end='2027年11月30日'; rent='3000'; deposit='3000'; cycle='押一付三' },
    @{ a='张某某'; b='刘某某'; start='2027年1月1日';   end='2027年12月31日'; rent='4500'; deposit='4500'; cycle='押一付三' },
    @{ a='陈某某'; b='赵某某'; start='2026年9月1日';   end='2027年8月31日';  rent='2800'; deposit='2800'; cycle='押一付一' },
    @{ a='周某某'; b='吴某某'; start='2027年3月15日';  end='2028年3月14日';  rent='5200'; deposit='5200'; cycle='押二付一' },
    @{ a='郑某某'; b='孙某某'; start='2026年6月1日';   end='2027年5月31日';  rent='3800'; deposit='3800'; cycle='押一付三' },
    @{ a='冯某某'; b='褚某某'; start='2027年2月1日';   end='2028年1月31日';  rent='6000'; deposit='6000'; cycle='押一付六' },
    @{ a='卫某某'; b='蒋某某'; start='2026年10月1日';  end='2027年9月30日';  rent='2200'; deposit='2200'; cycle='押一付一' },
    @{ a='沈某某'; b='韩某某'; start='2027年4月1日';   end='2028年3月31日';  rent='4100'; deposit='4100'; cycle='押一付三' },
    @{ a='杨某某'; b='朱某某'; start='2026年12月15日'; end='2027年12月14日'; rent='3500'; deposit='3500'; cycle='押一付二' },
    @{ a='秦某某'; b='尤某某'; start='2027年5月1日';   end='2028年4月30日';  rent='4800'; deposit='4800'; cycle='押一付三' }
)

$titleFont = New-Object System.Drawing.Font('Microsoft YaHei', 30, [System.Drawing.FontStyle]::Bold)
$bodyFont  = New-Object System.Drawing.Font('Microsoft YaHei', 18)
$brush     = [System.Drawing.Brushes]::Black

for ($i = 0; $i -lt $contracts.Count; $i++) {
    $c = $contracts[$i]

    $bmp = New-Object System.Drawing.Bitmap(1240, 1754)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.Clear([System.Drawing.Color]::White)
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

    $g.DrawString('房屋租赁合同', $titleFont, $brush, 400, 150)

    $lines = @(
        ('甲方：' + $c.a),
        ('乙方：' + $c.b),
        '房屋地址：湖南省长沙市岳麓区麓山南路 932 号 3 栋 502',
        ('租期自 ' + $c.start + ' 至 ' + $c.end + '。'),
        ('月租金 ' + $c.rent + ' 元，押金 ' + $c.deposit + ' 元，' + $c.cycle + '。'),
        '提前退租需支付一个月租金作为违约金。',
        '到期前 30 天可协商续租。',
        '本合同一式两份，甲乙双方各执一份。'
    )

    $y = 300
    foreach ($line in $lines) {
        $g.DrawString($line, $bodyFont, $brush, 120, $y)
        $y += 90
    }

    $path = Join-Path $outDir ('contract_{0:D2}.png' -f ($i + 1))
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)

    $g.Dispose()
    $bmp.Dispose()
    Write-Host "saved $path"
}

$rows = for ($i = 0; $i -lt $contracts.Count; $i++) {
    $c = $contracts[$i]
    [pscustomobject]@{
        file      = 'contract_{0:D2}.png' -f ($i + 1)
        partyA    = $c.a
        partyB    = $c.b
        startDate = ($c.start -replace '年','-' -replace '月','-' -replace '日','')
        endDate   = ($c.end -replace '年','-' -replace '月','-' -replace '日','')
        rent      = $c.rent
        deposit   = $c.deposit
    }
}
$rows | Export-Csv -Path 'D:\InfoGuard\samples\expected.csv' -NoTypeInformation -Encoding UTF8
Write-Host "expected.csv written"
