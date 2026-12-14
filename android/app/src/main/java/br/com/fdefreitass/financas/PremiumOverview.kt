package br.com.fdefreitass.financas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import java.time.YearMonth
import java.util.Locale

fun dailyValues(entries:List<Entry>,days:Int,incomeOnly:Boolean=false):List<Long>{
 val by=LongArray(days)
 entries.forEach{r->
  val day=r.date.substring(8,10).toIntOrNull()?:0
  if(day in 1..days)by[day-1]+=if(incomeOnly){if(r.kind=="income")r.cents else 0L}else if(r.kind=="income")r.cents else -r.cents
 }
 var accumulated=0L
 return listOf(0L)+by.map{accumulated+=it;accumulated}
}
@Composable fun QuickIcon(name:String,label:String,onClick:()->Unit,enabled:Boolean=true){
 FilledTonalIconButton(onClick=onClick,enabled=enabled,modifier=Modifier.size(37.dp).semantics{contentDescription=label},shape=RoundedCornerShape(12.dp)){AnalistaIcon(name,Modifier.size(19.dp))}
}
@Composable fun PremiumMetric(label:String,value:String,detail:String,icon:String,modifier:Modifier=Modifier){
 Card(modifier,shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)){
  Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){AnalistaIcon(icon,Modifier.size(17.dp),MaterialTheme.colorScheme.primary);Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
   Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,letterSpacing=(-0.7).sp)
   Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
  }
 }
}
@Composable private fun FlowChart(rows:List<Entry>,month:YearMonth,hidden:Boolean,available:Boolean){
 var incomeOnly by remember{mutableStateOf(false)}
 val values=dailyValues(rows,month.lengthOfMonth(),incomeOnly)
 val accent=MaterialTheme.colorScheme.primary
 val grid=MaterialTheme.colorScheme.outlineVariant
 Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),elevation=CardDefaults.cardElevation(defaultElevation=2.dp)){
  Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("Fluxo financeiro",style=MaterialTheme.typography.titleMedium)
   Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
    FilterChip(selected=!incomeOnly,onClick={incomeOnly=false},label={Text("Resultado")})
    FilterChip(selected=incomeOnly,onClick={incomeOnly=true},label={Text("Receitas")})
   }
   if(hidden||!available)Box(Modifier.fillMaxWidth().height(100.dp),contentAlignment=Alignment.Center){Text(if(hidden)"Valores ocultos" else "Sem dados disponíveis")}
   else{
    val hi=maxOf(1L,values.maxOrNull()?:0)
    val lo=minOf(0L,values.minOrNull()?:0)
    Canvas(Modifier.fillMaxWidth().height(132.dp).semantics{contentDescription="Gráfico acumulado de valores cadastrados"}){
     val h=size.height;val w=size.width
     fun x(i:Int)=i.toFloat()/month.lengthOfMonth()*w
     fun y(v:Long)=((hi.toDouble()-v)/(hi.toDouble()-lo)*h).toFloat()
     for(i in 0..3){val yp=h*i/3;drawLine(grid,Offset(0f,yp),Offset(w,yp),strokeWidth=1.dp.toPx())}
     val path=Path().apply{moveTo(0f,y(values.first()));values.drop(1).forEachIndexed{i,v->lineTo(x(i+1),y(values[i]));lineTo(x(i+1),y(v))}}
     val area=Path().apply{addPath(path);lineTo(w,y(0));lineTo(0f,y(0));close()}
     drawPath(area,Brush.verticalGradient(listOf(accent.copy(alpha=.27f),accent.copy(alpha=.03f))))
     drawPath(path,accent,style=Stroke(width=2.4.dp.toPx(),join=StrokeJoin.Round))
     drawCircle(accent,3.2.dp.toPx(),Offset(w-3.2.dp.toPx(),y(values.last()).coerceIn(3.2.dp.toPx(),h-3.2.dp.toPx())))
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){listOf("01","10","20",month.lengthOfMonth().toString()).forEach{Text(it,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
    Text("Máx. "+money(if(values.all{it==0L})0 else hi)+" · Mín. "+money(lo),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
   }
   val income=rows.filter{it.kind=="income"}.sumOf{it.cents}
   val expense=rows.filter{it.kind=="expense"}.sumOf{it.cents}
   val pct=if(income>0)expense.toDouble()/income else null
   HorizontalDivider(color=grid)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Renda comprometida",style=MaterialTheme.typography.labelMedium);Text(if(hidden||!available||pct==null)"—" else String.format(Locale.forLanguageTag("pt-BR"),"%.1f%%",pct*100),fontWeight=FontWeight.SemiBold)}
   LinearProgressIndicator(progress={if(hidden||!available||pct==null)0f else pct.toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(20.dp)))
  }
 }
}
@Composable fun PremiumOverview(s:Session,month:YearMonth,revision:Int,rows:List<Entry>,cards:List<CardInvoice>,available:Boolean,hidden:Boolean,enabled:Boolean,onEntry:(String)->Unit,onTab:(Int)->Unit){
 val format:(Long)->String={if(!available)"—" else if(hidden)"••••••" else money(it)}
 val income=rows.filter{it.kind=="income"}.sumOf{it.cents}
 val expense=rows.filter{it.kind=="expense"}.sumOf{it.cents}
 var planning by remember(month,revision){mutableStateOf<Planning?>(null)}
 LaunchedEffect(s.userId,month,revision){
  try{planning=Api.planning(s,month)}catch(e:CancellationException){throw e}catch(_:Exception){}
 }
 Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(Brush.linearGradient(listOf(Color(0xFF173961),Color(0xFF365F9B),Color(0xFF83B6EA))))){
  Canvas(Modifier.matchParentSize()){
   drawCircle(Color(0xFFC9E4FF).copy(alpha=.22f),radius=size.width*.64f,center=Offset(size.width*1.16f,size.height*1.96f),style=Stroke(width=42.dp.toPx()))
   drawCircle(Color(0xFFDDEEFF).copy(alpha=.16f),radius=size.width*.78f,center=Offset(size.width*1.2f,size.height*2.2f),style=Stroke(width=30.dp.toPx()))
  }
  Column(Modifier.padding(23.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Resultado previsto do mês",color=Color(0xFFE1EDFF),style=MaterialTheme.typography.labelLarge)
   Text(format(result(rows)),color=Color.White,fontSize=38.sp,lineHeight=43.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1.8).sp)
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){AnalistaIcon(if(result(rows)>=0)"expense" else "income",Modifier.size(18.dp),Color.White);Text(if(!available)"Consultando registros" else if(hidden)"Valores ocultos" else if(result(rows)>=0)"Resultado positivo ou equilibrado" else "Resultado negativo",color=Color.White,style=MaterialTheme.typography.labelMedium)}
   Text("Realizado: "+format(result(rows,true)),color=Color(0xFFD7E6FA),style=MaterialTheme.typography.bodySmall)
   Text("Não representa saldo bancário",color=Color(0xFFD7E6FA),style=MaterialTheme.typography.bodySmall)
  }
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
  PremiumMetric("Receitas",format(income),if(available)rows.count{it.kind=="income"}.toString()+" lançamentos" else "—","income",Modifier.weight(1f))
  PremiumMetric("Despesas",format(expense),if(available)rows.count{it.kind=="expense"}.toString()+" lançamentos" else "—","expense",Modifier.weight(1f))
 }
 FlowChart(rows,month,hidden,available)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  OutlinedButton(onClick={onEntry("income")},enabled=enabled,modifier=Modifier.weight(1f),shape=RoundedCornerShape(15.dp)){AnalistaIcon("plus",Modifier.size(19.dp));Spacer(Modifier.width(5.dp));Text("Nova receita")}
  Button(onClick={onEntry("expense")},enabled=enabled,modifier=Modifier.weight(1f),shape=RoundedCornerShape(15.dp)){AnalistaIcon("minus",Modifier.size(19.dp));Spacer(Modifier.width(5.dp));Text("Nova despesa")}
 }
 val p=planning
 val limit=p?.budgets?.sumOf{it.limit}?:0L
 val committed=p?.budgets?.sumOf{it.committed}?:0L
 val goal=p?.goals?.firstOrNull()
 val card=cards.firstOrNull{!it.archived}?:cards.firstOrNull()
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
  Card(Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
    Text("Orçamentos",style=MaterialTheme.typography.titleMedium)
    Text(if(p==null)"Consulte o planejamento" else if(limit==0L)"Sem orçamento" else format(committed),fontWeight=FontWeight.SemiBold)
    if(limit>0){LinearProgressIndicator(progress={if(hidden)0f else (committed.toDouble()/limit).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth());Text("Limite: "+format(limit),style=MaterialTheme.typography.bodySmall)}
    TextButton(onClick={onTab(3)},enabled=enabled){Text("Detalhes")}
   }
  }
  Card(Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
    Text("Metas",style=MaterialTheme.typography.titleMedium)
    Text(goal?.name?:"Seu próximo objetivo",style=MaterialTheme.typography.bodyMedium)
    if(goal!=null){Text(format(goal.saved),fontWeight=FontWeight.SemiBold);LinearProgressIndicator(progress={if(hidden)0f else (goal.saved.toDouble()/goal.target).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())}
    TextButton(onClick={onTab(3)},enabled=enabled){Text("Ver metas")}
   }
  }
 }
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
  Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Cartões",style=MaterialTheme.typography.titleMedium);TextButton(onClick={onTab(2)},enabled=enabled){Text("Gerenciar")}}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.weight(1f).height(84.dp).background(Brush.linearGradient(listOf(Color(0xFF79A9DC),Color(0xFF2C5B92),Color(0xFF142D4F))),RoundedCornerShape(16.dp))){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){AnalistaIcon("wallet",Modifier.size(20.dp),Color.White);Text(card?.name?:"Seus cartões",color=Color.White,fontWeight=FontWeight.SemiBold)}}
    Column(Modifier.weight(1f)){Text("Em aberto no mês",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(if(card==null)"Sem cartão" else format(card.pending),style=MaterialTheme.typography.titleMedium)}
   }
  }
 }
}
