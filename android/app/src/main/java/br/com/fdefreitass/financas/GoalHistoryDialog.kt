package br.com.fdefreitass.financas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable fun GoalHistoryDialog(s:Session,g:SavingsGoal,revision:Int,onClose:()->Unit,onEdit:(JSONObject)->Unit,onChanged:()->Unit){
 val scope=rememberCoroutineScope()
 var offset by remember(g.id){mutableIntStateOf(0)}
 var reload by remember{mutableIntStateOf(0)}
 var data by remember{mutableStateOf<JSONObject?>(null)}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 var deleting by remember{mutableStateOf<JSONObject?>(null)}
 LaunchedEffect(s.userId,g.id,revision,offset,reload){
  data=null;error=""
  try{data=Api.goalHistory(s,g.id,offset)}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível consultar o histórico."}
 }
 AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Histórico: "+g.name)},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   data?.let{d->
    val total=d.getLong("total")
    Text(money(d.getLong("saved"))+" guardados · "+total+" contribuições")
    val rows=d.getJSONArray("rows")
    if(rows.length()==0)Text("Nenhuma contribuição nesta página.")
    for(i in 0 until rows.length()){
     val row=rows.getJSONObject(i)
     HorizontalDivider()
     Text(money(row.getLong("amount_cents")),style=MaterialTheme.typography.titleMedium)
     Text(row.getString("occurred_on").split("-").reversed().joinToString("/"))
     val note=row.getString("note");if(note.isNotBlank())Text(note)
     Row{TextButton(enabled=!busy,onClick={onEdit(row)}){Text("Editar")};TextButton(enabled=!busy,onClick={deleting=row}){Text("Excluir")}}
    }
    Row{TextButton(enabled=!busy&&offset>0,onClick={offset=maxOf(0,offset-50)}){Text("Anterior")};TextButton(enabled=!busy&&offset+50<total,onClick={offset+=50}){Text("Próxima")}}
   }
   if(data==null&&error.isBlank())LinearProgressIndicator(Modifier.fillMaxWidth())
   if(error.isNotBlank()){Text(error,color=MaterialTheme.colorScheme.error);TextButton(enabled=!busy,onClick={reload++}){Text("Atualizar")}}
  }
 },confirmButton={TextButton(enabled=!busy,onClick=onClose){Text("Fechar")}})
 deleting?.let{row->AlertDialog(onDismissRequest={if(!busy)deleting=null},title={Text("Excluir contribuição?")},text={Text("O progresso será recalculado, sem alterar o extrato.")},confirmButton={TextButton(enabled=!busy,onClick={scope.launch{busy=true;error="";try{Api.deleteContribution(s,row.getString("id"),g.id);deleting=null;offset=0;reload++;onChanged()}catch(e:CancellationException){throw e}catch(e:Exception){deleting=null;error="Não foi possível excluir. Atualize o histórico."}finally{busy=false}}}){Text("Excluir")}},dismissButton={TextButton(enabled=!busy,onClick={deleting=null}){Text("Cancelar")}})}
}
