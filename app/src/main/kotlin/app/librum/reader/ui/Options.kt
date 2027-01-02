@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package app.librum.reader.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun Panel(title:String, close:()->Unit, content:@Composable ColumnScope.()->Unit) {
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(top=4.dp, bottom=28.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style=MaterialTheme.typography.headlineSmall)
                IconButton(close) { Icon(LibrumIcons.Close,"Close $title") }
            }
            content()
        }
    }
}

@Composable
fun Toggle(label:String, checked:Boolean, change:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(role=Role.Switch){ change(!checked) },
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(checked,null)
    }
}

@Composable
fun Choices(label:String, values:List<String>, index:Int, choose:(Int)->Unit) {
    Text(label,style=MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i,value -> FilterChip(i==index,{choose(i)},{Text(value)}) }
    }
}

@Composable
fun Field(label:String,value:String,change:(String)->Unit) {
    OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={ Text(label) })
}
