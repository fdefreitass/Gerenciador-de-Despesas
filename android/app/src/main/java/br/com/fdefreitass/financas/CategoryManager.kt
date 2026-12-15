package br.com.fdefreitass.financas

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable fun CategoryManager(s:Session,catalog:CategoryCatalog,loadError:String,onChanged:()->Unit){
 val scope=rememberCoroutineScope()
 var kind by remember{mutableStateOf("expense")}
 var name by remember{mutableStateOf("")}
 var parent by remember{mutableStateOf("Alimentação")}
 var sub by remember{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 val choices=categoryNames(kind,catalog)
 fun act(block:suspend ()->Unit){
  if(busy)return
  scope.launch{busy=true;error="";try{block();onChanged()}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível concluir. Confira nomes duplicados e a conexão."}finally{busy=false}}
 }
 Card(Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Categorias e subcategorias",style=MaterialTheme.typography.titleLarge)
   Text("Arquivar preserva os registros anteriores. Categorias padrão permanecem disponíveis.",style=MaterialTheme.typography.bodySmall)
   Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf("expense" to "Despesas","income" to "Receitas").forEach{(k,label)->FilterChip(selected=kind==k,onClick={kind=k;parent=categories.getValue(k).first()},label={Text(label)},enabled=!busy)}
   }
   OutlinedTextField(name,{name=it.take(60)},label={Text("Nova categoria")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
   Button(onClick={if(choices.any{it.equals(name.trim(),true)})error="Categoria já existe." else act{Api.addCategory(s,kind,name);name=""}},enabled=!busy&&loadError.isBlank()&&name.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Adicionar categoria")}
   var expanded by remember{mutableStateOf(false)}
   Box{OutlinedButton(onClick={expanded=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(parent)}
    DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){choices.forEach{n->DropdownMenuItem(text={Text(n)},onClick={parent=n;expanded=false})}}
   }
   OutlinedTextField(sub,{sub=it.take(60)},label={Text("Nova subcategoria")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
   Button(onClick={act{Api.addCategory(s,kind,sub,parent);sub=""}},enabled=!busy&&loadError.isBlank()&&sub.isNotBlank()&&parent in choices,modifier=Modifier.fillMaxWidth()){Text("Adicionar subcategoria")}
   (categories.getValue(kind)+catalog.categories.filter{it.kind==kind}.map{it.name}).distinct().forEach{n->
    val row=catalog.categories.find{it.kind==kind&&it.name==n}
    HorizontalDivider()
    Text(n+(if(row?.archived==true)" · Arquivada" else ""),style=MaterialTheme.typography.titleMedium)
    if(row!=null)TextButton(enabled=!busy,onClick={act{Api.archiveCategory(s,row.kind,row.name,!row.archived)}}){Text(if(row.archived)"Restaurar categoria" else "Arquivar categoria")}
    catalog.subs.filter{it.kind==kind&&it.category==n}.forEach{x->
     Text("↳ "+x.name+(if(x.archived)" · Arquivada" else ""),style=MaterialTheme.typography.bodyMedium)
     TextButton(enabled=!busy,onClick={act{Api.archiveCategory(s,x.kind,x.name,!x.archived,x.category)}}){Text(if(x.archived)"Restaurar subcategoria" else "Arquivar subcategoria")}
    }
   }
   if(error.isNotBlank()||loadError.isNotBlank())Text(loadError.ifBlank{error},color=MaterialTheme.colorScheme.error)
  }
 }
}
