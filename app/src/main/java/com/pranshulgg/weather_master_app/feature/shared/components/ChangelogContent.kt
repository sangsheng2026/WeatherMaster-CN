package com.pranshulgg.weather_master_app.feature.shared.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pranshulgg.weather_master_app.BuildConfig
import com.pranshulgg.weather_master_app.R
import com.pranshulgg.weather_master_app.core.ui.components.Gap


@Composable
fun ChangelogContent(hideSheet: () -> Unit) {
    Column(Modifier.heightIn(max = 700.dp)) {
        Text(
            "更新记录 ${BuildConfig.APP_VERSION}",
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider()

        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .weight(1f)
        ) {
            Gap(5.dp)
            ChangelogBox {
                ChangelogHeader("本版（3.11.0-cn7）")
                ChangelogText("城市搜索支持中文：直接输入「太原」「杭州」这类中文地名就能搜到，拼音也照样能用。新增小米天气的城市库作为首选搜索源，返回中文名，并且能精确到区县")
                ChangelogText("修复首页地名变成英文（如「小店区, China」）：地名与国家名的查询语言之前被写死成英文。修复后显示为「太原, 小店区」这样的中文层级，中国位置不再带国名后缀")
                ChangelogText("修复定时预报通知从来收不到：收到闹钟时没有把后台工作挂住，拉天气的过程中进程就可能被系统回收；另外重启手机会丢失闹钟。现在会正常送达，并在重启、更新后自动恢复")
                ChangelogText("通知标题改成中文（今天／明天）")
                ChangelogText("修复桌面小组件不刷新：之前只有打开「后台更新」才会更新，而那个开关默认是关的。现在小组件会自己在后台每 15 分钟刷新一次，添加小组件或打开应用时也会立即刷新，不需要常驻后台，也不会发通知")
            }
            ChangelogBox {
                ChangelogHeader("3.11.0-cn6")
                ChangelogText("修复：湿度、气压、露点、紫外线、能见度详情页一直显示「暂无天气数据」。原因是数据源没提供逐时序列，现在会自动补齐；补不到时显示当前值而不是空白")
                ChangelogText("空气质量改用中国环境监测总站（CNEMC）的官方数据，不再依赖境外接口；等级按国标分段，和手机自带天气对得上")
                ChangelogText("新增天气预警：直接显示中央/地方气象台的官方预警（含防御指南）。同一条预警被反复发布时只显示最新一条")
                ChangelogText("新增「首页显示体感温度」开关：设置 → 外观 → 首页显示体感温度")
                ChangelogText("补齐汉化：首次启动的定位引导页、许可页、日期格式选项、通知开关、污染物说明、露点等级等之前还是英文")
            }
            ChangelogBox {
                ChangelogHeader("3.11.0-cn5")
                ChangelogText("预测性返回：试过在运行时关掉，但系统的返回预览不受 App 控制，那个开关是无效的，已删除")
                ChangelogText("改为在 manifest 里直接关闭预测性返回，回到传统返回。侧滑不再是「页面缩成卡片预览」的效果")
                ChangelogText("页面的进入/返回转场保留上一版的短距离滑动 + 淡入淡出")
            }
            ChangelogBox {
                ChangelogHeader("3.11.0-cn4")
                ChangelogText("调整页面进入/返回的转场：改为短距离滑动配合淡入淡出，不再是从头到尾的慢淡出")
            }
            ChangelogBox {
                ChangelogHeader("3.11.0-cn3")
                ChangelogText("不再检查新版本，也不再弹「有新版本可用」提示")
                ChangelogText("手动刷新不再有 15 分钟冷却，想刷就刷")
            }
            ChangelogBox {
                ChangelogHeader("上一版（3.11.0-cn2）")
                ChangelogText("位置在中国时，天气数据源默认使用中国天气网，不用再手动改")
                ChangelogText("设置里的「支持」换成了「项目仓库」，可以直接跳去看源码、下载新版、提 issue")
                ChangelogText("服务条款与隐私政策改成中文，并按本分发版的实际情况重写")
                ChangelogText("外观默认值调整：跟随系统主题、开启动态配色、关闭小青蛙布局")
                ChangelogText("「后台更新」页只保留电池优化等工具，去掉自动刷新开关和更新间隔")
                ChangelogText("移除「加入 Discord 社区」入口")
            }
            ChangelogBox {
                ChangelogHeader("3.11.0-cn1")
                ChangelogText("地名查询不再阻塞天气请求，首次加载从 32 秒降到 4 秒")
                ChangelogText("内置 509 个中国省市中心点，城市名改为离线解析")
                ChangelogText("修复首页地名更新后不刷新的问题")
                ChangelogText("刷新转圈只跟天气请求走")
            }
            ChangelogBox {
                ChangelogHeader("说明")
                ChangelogText("本项目基于上游 WeatherMaster，上游的完整更新日志见项目仓库 Releases 页面")
            }
        }

        Button(
            onClick = hideSheet, modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shapes = ButtonDefaults.shapes()
        ) {
            Text(stringResource(R.string.action_ok))
        }
    }
}

@Composable
private fun ChangelogBox(content: @Composable () -> Unit) {
    Column(Modifier.padding(vertical = 5.dp, horizontal = 16.dp)) {
        content()
    }
}

@Composable
private fun ChangelogText(text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            "•",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text.trim(),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ChangelogSubText(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(start = 12.dp)
    ) {
        Text(
            "•",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text.trim(),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ChangelogHeader(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.secondary,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(bottom = 3.dp)
    )
}