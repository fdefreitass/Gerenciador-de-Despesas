package br.com.fdefreitass.financas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.math.BigDecimal

@Composable fun WealthPanel(s:Session,revision:Int){
 val scope=rememberCoroutineScope()
 var data by remember(s.userId){mutableStateOf<JSONObject?>(null)}
 var reload by remember{mutableIntStateOf(0)}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 var kind by remember{mutableStateOf("asset")}
 var name by remember{mutableStateOf("")}
 var value by remember{mutableStateOf("")}
 var edit by remember{mutableStateOf<String?>(null)}
 val labels=mapOf("asset" to "Bem","investment" to "Investimento","debt" to "Dívida externa")
 LaunchedEffect(s.userId,revision,reload){
  data=null
  try{data=Api.wealth(s)}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível consultar patrimônio."}
 }
 fun reset(){edit=null;kind="asset";name="";value=""}
 fun act(block:suspend ()->Unit){
  if(busy)return
  scope.launch{busy=true;error="";try{block();reload++}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível concluir. Confira os dados."}finally{busy=false}}
 }
 Card(Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("Evolução patrimonial",style=MaterialTheme.typography.titleLarge)
   Text("Estimativa dos bens, investimentos, dívidas externas e saldos cadastrados. Não repita contas ou dívidas de cartão já calculadas. Metas não são somadas como patrimônio.",style=MaterialTheme.typography.bodySmall)
   data?.let{d->
    Text("PATRIMÔNIO LÍQUIDO ESTIMADO",style=MaterialTheme.typography.labelSmall)
    Text(money(d.getLong("net")),style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
    listOf("Ativos" to "assets","Passivos" to "liabilities","Saldos positivos" to "cash_assets","Saldos negativos" to "overdraft","Bens e investimentos" to "manual_assets","Cartões em aberto estimados" to "card_debt","Dívidas externas" to "manual_debts").forEach{(label,key)->
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,Modifier.weight(1f));Text(money(d.getLong(key)))}
    }
    Text("${d.getInt("configured")} de ${d.getInt("account_count")} contas com saldo calculável. Compras antigas sem data de compra contam a partir do vencimento.",style=MaterialTheme.typography.bodySmall)
    HorizontalDivider()
    Text("Histórico de posições registradas",style=MaterialTheme.typography.titleMedium)
    Text("Registre a posição de hoje. Atualizações no mesmo dia substituem a posição daquele dia.",style=MaterialTheme.typography.bodySmall)
    Button(onClick={act{Api.snapshotWealth(s)}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Registrar posição de hoje")}
    val a=d.getJSONArray("history")
    val rows=(maxOf(0,a.length()-30) until a.length()).map{a.getJSONObject(it)}
    val nets=rows.map{it.getLong("assets")-it.getLong("liabilities")}
    val line=MaterialTheme.colorScheme.primary
    if(nets.size>1)Canvas(Modifier.fillMaxWidth().height(100.dp)){
     val lo=minOf(0L,nets.minOrNull()?:0L)
     val hi=maxOf(0L,nets.maxOrNull()?:0L)
     val range=(hi-lo).coerceAtLeast(1)
     fun point(i:Int)=Offset(size.width*i/(nets.size-1),size.height*(1f-((nets[i]-lo).toDouble()/range).toFloat()))
     for(i in 1 until nets.size)drawLine(line,point(i-1),point(i),strokeWidth=3.dp.toPx())
    }
    if(rows.isEmpty())Text("Nenhuma posição registrada.")
    rows.asReversed().forEach{h->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(h.getString("snapshot_on"));Text(money(h.getLong("assets")-h.getLong("liabilities")))}}
   }
   HorizontalDivider()
   Text(if(edit==null)"Adicionar item patrimonial" else "Atualizar valor",style=MaterialTheme.typography.titleMedium)
   labels.forEach{(k,label)->FilterChip(selected=kind==k,onClick={kind=k},label={Text(label)},enabled=!busy&&edit==null)}
   OutlinedTextField(name,{name=it.take(80)},label={Text("Nome")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(value,{value=it},label={Text("Valor atual (R$)")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
   Button(onClick={act{
    val cents=if(Regex("0([,.]0{1,2})?").matches(value.trim()))0L else parseCents(value)
    Api.saveWealthItem(s,edit,kind,name,cents);reset()
   }},enabled=!busy&&data!=null&&name.isNotBlank()&&value.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Salvar item")}
   if(edit!=null)TextButton(onClick={reset()},enabled=!busy){Text("Cancelar edição")}
   data?.getJSONArray("items")?.let{a->for(i in 0 until a.length()){
    val item=a.getJSONObject(i)
    val id=item.getString("id")
    val archived=item.getBoolean("archived")
    HorizontalDivider()
    Text(item.getString("name")+(if(archived)" · Arquivado" else ""),style=MaterialTheme.typography.titleMedium)
    Text((labels[item.getString("kind")]?:"")+" · "+money(item.getLong("value_cents")))
    Row{
     TextButton(enabled=!busy,onClick={edit=id;kind=item.getString("kind");name=item.getString("name");value=BigDecimal.valueOf(item.getLong("value_cents"),2).toPlainString().replace('.',',')}){Text("Editar valor")}
     TextButton(enabled=!busy,onClick={act{Api.archiveWealthItem(s,id,!archived)}}){Text(if(archived)"Restaurar" else "Arquivar")}
    }
   }}
   if(data==null&&error.isBlank())LinearProgressIndicator(Modifier.fillMaxWidth())
   if(error.isNotBlank()){Text(error,color=MaterialTheme.colorScheme.error);TextButton(onClick={error="";reload++},enabled=!busy){Text("Tentar novamente")}}
  }
 }
}
