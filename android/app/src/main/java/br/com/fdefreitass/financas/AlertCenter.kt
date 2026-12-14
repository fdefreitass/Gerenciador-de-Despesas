package br.com.fdefreitass.financas

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException

@Composable fun AlertCenter(s:Session,revision:Int){
 var days by remember{mutableIntStateOf(7)}
 var priorityOnly by remember{mutableStateOf(false)}
 var expanded by remember{mutableStateOf(false)}
 var retry by remember{mutableIntStateOf(0)}
 var data by remember(days,revision,retry){mutableStateOf<AlertSnapshot?>(null)}
 var failed by remember(days,revision,retry){mutableStateOf(false)}
 LaunchedEffect(s.userId,days,revision,retry){
  try{data=Api.alerts(s,days)}catch(e:CancellationException){throw e}catch(_:Exception){failed=true}
 }
 Card(Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   val a=data
   Text("Central de alertas"+(a?.let{" ("+it.total+")"}?:""),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
   Text("Vencimentos, atrasos e planejamento. Avisos internos, sem notificações externas.",style=MaterialTheme.typography.bodySmall)
   if(failed){Text("Não foi possível consultar os alertas.",color=MaterialTheme.colorScheme.error);TextButton(onClick={retry++}){Text("Tentar novamente")}}
   else if(a==null)LinearProgressIndicator(Modifier.fillMaxWidth())
   else{
    if(a.total==0L)Text("Nenhum alerta ativo.")
    else Text("Existem "+a.total+" aviso(s).")
    TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Recolher" else "Ver alertas e configurações")}
   }
   if(expanded){
    Text("Antecedência dos vencimentos",style=MaterialTheme.typography.labelLarge)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     listOf(3,7,15).forEach{n->FilterChip(selected=days==n,onClick={days=n},label={Text(n.toString()+" dias")},modifier=Modifier.weight(1f))}
    }
    FilterChip(selected=priorityOnly,onClick={priorityOnly=!priorityOnly},label={Text("Somente prioritários")})
    TextButton(onClick={retry++}){Text("Atualizar")}
    if(a!=null){
     if(a.total>a.alerts.size)Text("Mostrando os primeiros "+a.alerts.size+" de "+a.total+" avisos.",style=MaterialTheme.typography.bodySmall)
     val shown=a.alerts.filter{!priorityOnly||it.severity=="critical"}
     if(shown.isEmpty())Text("Não há alertas para esta seleção.")
     shown.forEach{r->
      HorizontalDivider()
      Text(alertTitle(r.kind),fontWeight=FontWeight.SemiBold,color=if(r.severity=="critical")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
      Text(r.title)
      Text(money(r.amount),fontWeight=FontWeight.Bold)
      Text(alertDetail(r),style=MaterialTheme.typography.bodySmall)
     }
    }
   }
  }
 }
}
