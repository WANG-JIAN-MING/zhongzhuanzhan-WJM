package app.quotadeck

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.tooling.preview.Preview

fun overviewAmount(site: Site,query: QueryState?): String {
 // Do not show a stale value as the current amount after a failed refresh.
 if(query?.error!=null) return "—"
 val balance=query?.balance ?: return "—"
 return if(balance.unlimited) "不限额" else "$ "+amount(balance.remaining,site.unit)
}

fun overviewProgress(query: QueryState?): Float? {
 if(query?.error!=null) return null
 val b=query?.balance ?: return null
 if(b.unlimited) return null
 val total=if(b.subscriptions.isNotEmpty()) b.subscriptions.sumOf { it.total } else b.remaining+b.used
 if(!total.isFinite() || total<=0 || !b.used.isFinite()) return null
 return (b.used/total).toFloat().coerceIn(0f,1f)
}

@Composable fun QuotaOverview(state: AppState, onOpenUsageLogs: (String) -> Unit) {
 Panel(spacing=8.dp,contentPadding=16.dp) {
  state.sites.forEachIndexed { index,site ->
   val query=state.queries[site.id]
   val isAccount=site.account && !site.subscription
   val previous=state.sites.getOrNull(index-1)
   if(isAccount && (previous?.account!=true || previous.subscription)) AccountOverviewHeader()
   Column(Modifier.fillMaxWidth().padding(vertical=if(isAccount) 0.dp else 3.dp),verticalArrangement=Arrangement.spacedBy(if(isAccount) 2.dp else 10.dp)) {
    val openLogs = { onOpenUsageLogs(site.id) }
    if(isAccount) AccountOverviewRow(site,query,openLogs)
    else if(site.subscription) SubscriptionOverview(site,query,openLogs)
    else {
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
      SiteLogShortcut(site.name, MaterialTheme.typography.bodyLarge, openLogs, Modifier.weight(1f))
      GentleValue(overviewAmount(site,state.queries[site.id]),style=MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.SemiBold))
     }
     val progress=overviewProgress(state.queries[site.id])
     val animatedProgress by animateFloatAsState(progress ?: 0f,tween(260),label="quota progress")
     LinearProgressIndicator(progress={animatedProgress},modifier=Modifier.fillMaxWidth().height(6.dp),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.outlineVariant)
    }
    val error=query?.error ?: if(isAccount) query?.balance?.todayError else null
    error?.let { Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error) }
   }
  }
 }
}

fun subscriptionWalletAmount(query: QueryState?, unit: Double): String {
 if(query?.error!=null) return "—"
 val balance=query?.balance ?: return "—"
 return balance.walletRemaining?.takeIf { balance.walletError==null }?.let { "$"+amount(it,unit) } ?: "—"
}

fun subscriptionWalletTodayAmount(query: QueryState?, unit: Double, day: UsageDay=usageDay()): String {
 if(query?.error!=null) return "—"
 val balance=query?.balance ?: return "—"
 return balance.walletTodayUsed?.takeIf { balance.walletTodayError==null && balance.walletTodayDate==day.date }?.let { "$"+amount(it,unit) } ?: "—"
}

private val logIconSize = 16.dp
private val logIconGap = 4.dp

@Composable
private fun SiteLogShortcut(name: String, style: TextStyle, onClick: () -> Unit, modifier: Modifier = Modifier) {
 Row(
  modifier.clickable(role = Role.Button, onClickLabel = "查看使用日志", onClick = onClick)
   .semantics { contentDescription = "查看${name}的使用日志" }
   .heightIn(min = 32.dp),
  horizontalArrangement = Arrangement.spacedBy(logIconGap),
  verticalAlignment = Alignment.CenterVertically
 ) {
  Text(name, Modifier.weight(1f, fill = false), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
  LineIcon("使用日志", Modifier.size(logIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
 }
}

@Composable private fun SubscriptionSummaryRow(middleWidth: Dp, rightWidth: Dp, left: String, middle: String, right: String, style: TextStyle, label: Boolean=false, consumed: Boolean=false, onOpenLogs: (() -> Unit)? = null) {
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
  val nameMeasurer=rememberTextMeasurer()
  val nameDensity=LocalDensity.current
  val namePixels=nameMeasurer.measure(left,style=style,softWrap=false).size.width
  val nameWidth = if (onOpenLogs == null) rightWidth else (rightWidth - logIconSize - logIconGap).coerceAtLeast(0.dp)
  val availablePixels=with(nameDensity) { nameWidth.toPx() }
  val nameScale=if(namePixels>0) (availablePixels/namePixels).coerceIn(.1f,1f) else 1f
  val nameStyle = style.copy(fontSize = (style.fontSize.value * nameScale).sp)
  if (onOpenLogs == null) {
   Text(left, Modifier.width(rightWidth), style = nameStyle, maxLines = 1, softWrap = false)
  } else {
   SiteLogShortcut(left, nameStyle, onOpenLogs, Modifier.width(rightWidth))
  }
  val color=if(label) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
  val consumedColor=overviewConsumptionColor()
  Text(middle,Modifier.width(middleWidth),style=style,color=if(consumed && middle.isNotEmpty()) consumedColor else color,maxLines=1,softWrap=false,textAlign=TextAlign.Center)
  Text(right,Modifier.width(rightWidth),style=style,color=if(consumed && right.isNotEmpty()) consumedColor else color,maxLines=1,softWrap=false,textAlign=TextAlign.End)
 }
}

@Composable private fun SubscriptionOverview(site: Site, query: QueryState?, onOpenLogs: () -> Unit) {
 val balance=overviewAmount(site,query).replace("$ ","$")
 val walletText=subscriptionWalletAmount(query,site.unit)
 val walletToday=subscriptionWalletTodayAmount(query,site.unit)
 val subs=query?.balance?.subscriptions.orEmpty()
 val dailyTexts=subs.map { if(query?.error==null) subscriptionTodayAmount(it,site.unit).replace("$ ","$") else "—" }
 val style=MaterialTheme.typography.bodySmall
 val measurer=rememberTextMeasurer()
 val density=LocalDensity.current
 // Allocate by measured amount width, then use these exact columns for every row.
 // Symmetric side columns keep the wallet centered; names shrink to fit one line.
 BoxWithConstraints(Modifier.fillMaxWidth()) {
  fun textWidth(text: String)=with(density) { measurer.measure(text,style=style,softWrap=false).size.width.toDp() }
  val naturalMiddle=maxOf(textWidth(walletText),textWidth(walletToday),60.dp)+2.dp
  val naturalRight=(listOf(balance,"剩余额度")+dailyTexts).maxOf { textWidth(it) }+2.dp
  val available=(maxWidth-12.dp).coerceAtLeast(1.dp)
  val sideNatural=maxOf(naturalRight,60.dp)
  val scale=(available/(sideNatural*2+naturalMiddle)).coerceIn(.1f,1f)
  val rightWidth=sideNatural*scale
  val middleWidth=(available-rightWidth*2).coerceAtLeast(1.dp)
  val fittedStyle=style.copy(fontSize=(style.fontSize.value*scale).sp)
  Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
   SubscriptionSummaryRow(middleWidth,rightWidth,"站点名称","钱包","剩余额度",fittedStyle,label=true)
   SubscriptionSummaryRow(middleWidth,rightWidth,site.name,walletText,balance,fittedStyle,onOpenLogs=onOpenLogs)
   if(subs.isEmpty()) {
    SubscriptionSummaryRow(middleWidth,rightWidth,"",walletToday,"",fittedStyle,consumed=true)
   } else subs.forEachIndexed { index,sub ->
    SubscriptionSummaryRow(middleWidth,rightWidth,sub.title,if(index==0) walletToday else "",dailyTexts[index],fittedStyle,consumed=true)
   }
   if(query?.error==null) {
    query?.balance?.walletError?.let { Text(it,style=style,color=MaterialTheme.colorScheme.error) }
    query?.balance?.walletTodayError?.let { Text(it,style=style,color=MaterialTheme.colorScheme.error) }
    subs.mapNotNull { it.todayError }.distinct().forEach { Text(it,style=style,color=MaterialTheme.colorScheme.error) }
   }
   val progress=overviewProgress(query)
   if(progress!=null) LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().padding(top=2.dp).height(6.dp),color=MaterialTheme.colorScheme.primary,trackColor=MaterialTheme.colorScheme.outlineVariant)
  }
 }
}

@Preview(name="Subscription 320dp",widthDp=320,showBackground=true)
@Composable private fun SubscriptionOverviewPreview() {
 val day=usageDay().date
 val sub=SubscriptionQuota("Pro月度套餐",10000.0,10000.0,8200.0,0.0,0,0,0,0,"calendar","",id=1,todayUsed=215.0,todayDate=day)
 MaterialTheme { Surface { Box(Modifier.padding(20.dp)) {
  SubscriptionOverview(Site(name="Claude服务",url="https://example.invalid",key="",subscription=true,unit=100.0),QueryState(balance=Balance(1800.0,8200.0,false,0,subscriptions=listOf(sub),walletRemaining=20000.0,walletTodayUsed=342.0,walletTodayDate=day)), onOpenLogs = {})
 } } }
}

@Composable private fun AccountColumns(content: @Composable RowScope.() -> Unit) {
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp),content=content)
}

@Composable private fun overviewConsumptionColor(): Color =
 if(MaterialTheme.colorScheme.surface.luminance()<0.5f) Color(0xFFFF8A80) else Color(0xFFB3261E)

// Equal side columns keep today's consumption at the geometric center of the card.
private const val accountSideWeight=1.2f
private const val accountDailyWeight=1f

@Composable private fun AccountOverviewHeader() {
 var showWalletInfo by remember { mutableStateOf(false) }
 val style=MaterialTheme.typography.labelMedium
 val color=MaterialTheme.colorScheme.onSurfaceVariant
 AccountColumns {
  Text("站点",Modifier.weight(accountSideWeight),style=style,color=color)
  Box(Modifier.weight(accountDailyWeight),contentAlignment=Alignment.Center) {
   Text("今日消耗 ⓘ",Modifier.clickable(role=Role.Button,onClickLabel="查看钱包消耗统计说明") { showWalletInfo=true }.padding(vertical=6.dp),style=style,color=color,textAlign=TextAlign.Center)
  }
  Text("余额",Modifier.weight(accountSideWeight),style=style,color=color,textAlign=TextAlign.End)
 }
 if(showWalletInfo) AlertDialog(
  onDismissRequest={ showWalletInfo=false },
  title={ Text("今日钱包消耗") },
  text={ Text("只统计今天从账户钱包扣除的金额，不包含订阅抵扣。") },
  confirmButton={ TextButton(onClick={ showWalletInfo=false }) { Text("知道了") } }
 )
}

@Composable private fun AccountAmountCell(text: String, style: TextStyle, color: Color, modifier: Modifier, alignment: Alignment=Alignment.CenterEnd) {
 val measurer=rememberTextMeasurer()
 val density=LocalDensity.current
 BoxWithConstraints(modifier,contentAlignment=alignment) {
  val width=measurer.measure(text,style=style,softWrap=false).size.width.coerceAtLeast(1)
  val factor=(with(density) { maxWidth.toPx() }/width).coerceIn(.1f,1f)
  GentleValue(text,style=style.copy(fontSize=(style.fontSize.value*factor).sp),color=color)
 }
}

@Composable private fun AccountOverviewRow(site: Site, query: QueryState?, onOpenLogs: () -> Unit) {
 val daily=if(query?.error==null) todayUsageAmount(query?.balance,site.unit) else "—"
 AccountColumns {
  SiteLogShortcut(site.name,MaterialTheme.typography.bodyMedium,onOpenLogs,Modifier.weight(accountSideWeight))
  val dailyColor=if(daily=="—") MaterialTheme.colorScheme.onSurfaceVariant else overviewConsumptionColor()
  AccountAmountCell(daily.replace("$ ","$"),MaterialTheme.typography.bodySmall,dailyColor,Modifier.weight(accountDailyWeight),alignment=Alignment.Center)
  AccountAmountCell(overviewAmount(site,query).replace("$ ","$"),MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.SemiBold),MaterialTheme.colorScheme.onSurface,Modifier.weight(accountSideWeight))
 }
}
