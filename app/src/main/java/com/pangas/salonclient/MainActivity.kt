package com.pangas.salonclient
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.text.SimpleDateFormat
import java.util.*
import com.google.firebase.firestore.FirebaseFirestore
val Gold=Color(0xFFFFC107); val Dark=Color(0xFF0F0F14); val CardDark=Color(0xFF1C1C24)
data class Svc(val name:String,val price:Int,val mins:Int)
// OWNER: edit these services/prices for the salon before giving app to clients
val SERVICES=listOf(Svc("Haircut",80,30),Svc("Haircut + Beard",120,45),Svc("Braids",350,180),Svc("Wash & Blow",150,60),Svc("Relaxer",200,90),Svc("Kids Cut",50,20))
val STAFF=listOf("Any staff","Thandi","Sipho","Lerato")
val TIMES=listOf("09:00","09:30","10:00","10:30","11:00","11:30","12:00","12:30","13:00","13:30","14:00","14:30","15:00","15:30","16:00","16:30","17:00")
class MainActivity:ComponentActivity(){override fun onCreate(b:Bundle?){super.onCreate(b);setContent{ClientApp()}}}
@OptIn(ExperimentalMaterial3Api::class,ExperimentalLayoutApi::class)
@Composable fun ClientApp(){
 val ctx=LocalContext.current
 val prefs=remember{ctx.getSharedPreferences("client",Context.MODE_PRIVATE)}
 var salon by remember{mutableStateOf(prefs.getString("salon","")?:"")}
 var number by remember{mutableStateOf(prefs.getString("number","")?:"")}
 var setup by remember{mutableStateOf(salon.isBlank()||number.isBlank())}
 var svc by remember{mutableStateOf(SERVICES[0])}
 var staff by remember{mutableStateOf(STAFF[0])}
 val fmt=SimpleDateFormat("yyyy-MM-dd",Locale.getDefault()); val dayFmt=SimpleDateFormat("EEE dd MMM",Locale.getDefault())
 val days=(0..13).map{val c=Calendar.getInstance();c.add(Calendar.DAY_OF_YEAR,it);fmt.format(c.time) to dayFmt.format(c.time)}
 var date by remember{mutableStateOf(days[0].first)}
 var time by remember{mutableStateOf("10:00")}
 var name by remember{mutableStateOf(prefs.getString("myname","")?:"")}
 var phone by remember{mutableStateOf(prefs.getString("myphone","")?:"")}
 var msg by remember{mutableStateOf("")}
 var salonCode by remember{mutableStateOf(prefs.getString("code","")?:"")}
 var serviceList by remember{mutableStateOf(SERVICES)}
 var staffList by remember{mutableStateOf(STAFF)}
 var taken by remember{mutableStateOf<Set<String>>(emptySet())}
 var myBooking by remember{mutableStateOf(prefs.getString("mybooking","")?:"")}
 LaunchedEffect(date,staff,svc,taken){
  val avail=TIMES.filter{t->
   val past=date==days[0].first&&run{val c=Calendar.getInstance();val now=c.get(Calendar.HOUR_OF_DAY)*60+c.get(Calendar.MINUTE)+30;val q=t.split(":");(q[0].toIntOrNull()?:0)*60+(q.getOrNull(1)?.toIntOrNull()?:0)<=now}
   val busy=taken.any{val pp=it.split("|");pp.size>=3&&pp[0]==date&&(staff=="Any staff"||pp[2]==staff||pp[2]=="Any staff")&&run{val bs=pp[1].split(":");val bStart=(bs[0].toIntOrNull()?:0)*60+(bs.getOrNull(1)?.toIntOrNull()?:0);val bDur=pp.getOrNull(4)?.toIntOrNull()?.takeIf{d->d>0}?:serviceList.firstOrNull{sv->sv.name==pp.getOrNull(3)}?.mins?:30;val ts=t.split(":");val start=(ts[0].toIntOrNull()?:0)*60+(ts.getOrNull(1)?.toIntOrNull()?:0);start<bStart+bDur&&bStart<start+svc.mins}}
   !past&&!busy
  }
  if(avail.isNotEmpty()&&time !in avail)time=avail[0]
 }
 LaunchedEffect(salonCode){
   if(salonCode.isNotBlank()){
     val db=FirebaseFirestore.getInstance()
     db.collection("salons").document(salonCode).addSnapshotListener{doc,_->
       if(doc!=null && doc.exists()){
         salon=doc.getString("name")?:salon
         val svcs=(doc.get("services") as? List<*>)?.mapNotNull{it as? Map<*,*>}?.map{Svc(it["name"].toString(),(it["price"] as? Number)?.toInt()?:0,(it["minutes"] as? Number)?.toInt()?:30)}
         if(!svcs.isNullOrEmpty()){serviceList=svcs;if(svcs.none{it.name==svc.name})svc=svcs[0]}
         val st=(doc.get("staff") as? List<*>)?.map{it.toString()}
         if(!st.isNullOrEmpty()){staffList=listOf("Any staff")+st;if(staff !in staffList)staff="Any staff"}
         msg="Connected to "+salon
       } else msg="Salon code not found. Check code in settings."
     }
     db.collection("salons").document(salonCode).collection("bookings").addSnapshotListener{snap,_->
       taken=snap?.documents?.map{(it.getString("date")?:"")+"|"+(it.getString("time")?:"")+"|"+(it.getString("staffName")?:"")+"|"+(it.getString("serviceName")?:"")+"|"+(it.getLong("minutes")?:0)}?.toSet()?:emptySet()
     }
   }
 }
 MaterialTheme(colorScheme=darkColorScheme(primary=Gold,background=Dark,surface=CardDark)){
  Scaffold(containerColor=Dark,topBar={TopAppBar(title={Column{Text(salon.ifBlank{"My Salon"}.uppercase(),color=Gold,fontWeight=FontWeight.Black,fontSize=22.sp,maxLines=1);Text("Book your appointment • by PANGAS",color=Color.Gray,fontSize=12.sp)}},actions={IconButton(onClick={setup=true}){Icon(Icons.Default.Settings,null,tint=Gold)}},colors=TopAppBarDefaults.topAppBarColors(containerColor=Dark))}){pad->
   LazyColumn(Modifier.padding(pad).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    item{Text("Choose Service",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)}
    items(serviceList){s->Card(onClick={svc=s},colors=CardDefaults.cardColors(containerColor=if(svc==s)Color(0xFF3A2F00) else CardDark),border=if(svc==s)BorderStroke(2.dp,Gold) else null){Row(Modifier.padding(16.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text(s.name,color=Color.White,fontWeight=FontWeight.Bold);Text("${s.mins} min",color=Color.Gray)};Text("R${s.price}",color=Gold,fontWeight=FontWeight.Bold,fontSize=17.sp)}}}
    item{Text("Choose Staff",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)}
    item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){staffList.forEach{FilterChip(staff==it,{staff=it},label={Text(it)})}}}
    item{Text("Choose Day",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)}
    item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){days.forEach{(d,label)->FilterChip(date==d,{date=d},label={Text(label)})}}}
    item{Text("Choose Time",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)}
    item{FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){TIMES.forEach{t->val isTaken=(date==days[0].first&&run{val c=Calendar.getInstance();val now=c.get(Calendar.HOUR_OF_DAY)*60+c.get(Calendar.MINUTE)+30;val q=t.split(":");(q[0].toIntOrNull()?:0)*60+(q.getOrNull(1)?.toIntOrNull()?:0)<=now})||taken.any{val p=it.split("|");p.size>=3&&p[0]==date&&(staff=="Any staff"||p[2]==staff||p[2]=="Any staff")&&run{val bs=p[1].split(":");val bStart=(bs[0].toIntOrNull()?:0)*60+(bs.getOrNull(1)?.toIntOrNull()?:0);val bDur=p.getOrNull(4)?.toIntOrNull()?.takeIf{d->d>0}?:serviceList.firstOrNull{sv->sv.name==p.getOrNull(3)}?.mins?:30;val ts=t.split(":");val start=(ts[0].toIntOrNull()?:0)*60+(ts.getOrNull(1)?.toIntOrNull()?:0);start<bStart+bDur&&bStart<start+svc.mins}};FilterChip(time==t,{time=t},label={Text(if(isTaken)t+" X" else t)},enabled=!isTaken)}}}
    item{Text("Your Details",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)}
    item{OutlinedTextField(name,{name=it},label={Text("Your name")},modifier=Modifier.fillMaxWidth())}
    item{OutlinedTextField(phone,{phone=it},label={Text("Your phone / WhatsApp")},modifier=Modifier.fillMaxWidth())}
    item{Card(colors=CardDefaults.cardColors(containerColor=CardDark)){Column(Modifier.padding(16.dp)){Text("Your Booking",color=Gold,fontWeight=FontWeight.Bold);Text("${svc.name} • R${svc.price}\n$staff\n$date at $time",color=Color.White)}}}
    if(msg.isNotEmpty()) item{Text(msg,color=if(msg.startsWith("Booking sent")||msg.startsWith("Connected"))Color.Green else Color.Red)}
    item{Button(onClick={
      if(date==days[0].first&&run{val c=Calendar.getInstance();val now=c.get(Calendar.HOUR_OF_DAY)*60+c.get(Calendar.MINUTE)+30;val q=time.split(":");(q[0].toIntOrNull()?:0)*60+(q.getOrNull(1)?.toIntOrNull()?:0)<=now}){msg="That time has passed. Choose a later time.";return@Button};if(name.isBlank()||phone.isBlank()){msg="Enter your name and phone first";return@Button}
      prefs.edit().putString("myname",name).putString("myphone",phone).apply()
      val text="Hi $salon, I want to book:\n------------------------\nName: $name\nPhone: $phone\nService: ${svc.name} (R${svc.price})\nStaff: $staff\nDate: $date\nTime: $time\n------------------------\nPlease confirm. Sent from Salon Booking by PANGAS"
      val clean=number.filter{it.isDigit()}.let{if(it.startsWith("0"))"27"+it.drop(1) else it}
      if(salonCode.isBlank()){
        ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/$clean?text="+Uri.encode(text))))
        msg="Sent on WhatsApp. Add salon code in settings for instant booking."
      } else {
        val data=hashMapOf<String,Any>("client" to name,"phone" to phone,"serviceName" to svc.name,"price" to svc.price,"staffName" to staff,"date" to date,"time" to time,"minutes" to svc.mins,"imported" to false,"createdAt" to System.currentTimeMillis())
        FirebaseFirestore.getInstance().collection("salons").document(salonCode).collection("bookings").add(data)
          .addOnSuccessListener{ref->myBooking=ref.id+"|"+date+"|"+time+"|"+svc.name+"|"+staff;prefs.edit().putString("mybooking",myBooking).apply();msg="Booking sent. Salon will confirm on WhatsApp."}
          .addOnFailureListener{msg="Booking failed: check internet and salon code"}
      }
    },Modifier.fillMaxWidth().height(56.dp),colors=ButtonDefaults.buttonColors(containerColor=Gold)){Text("Book Now",color=Color.Black,fontWeight=FontWeight.Bold,fontSize=16.sp)}}
    if(myBooking.isNotBlank()) item{val mp=myBooking.split("|");Column{Text("My Booking: "+mp.getOrNull(3)+" • "+mp.getOrNull(4)+"\n"+mp.getOrNull(1)+" at "+mp.getOrNull(2),color=Color.White);Button(onClick={FirebaseFirestore.getInstance().collection("salons").document(salonCode).collection("bookings").document(mp[0]).delete().addOnSuccessListener{myBooking="";prefs.edit().remove("mybooking").apply();msg="Booking cancelled."}},colors=ButtonDefaults.buttonColors(containerColor=Color.Red)){Text("Cancel My Booking",color=Color.White)}}}
        item{Text("The salon will confirm your booking on WhatsApp.",color=Color.Gray,fontSize=12.sp)}
   }
  }
  if(setup){
   var sName by remember{mutableStateOf(salon)}; var sNum by remember{mutableStateOf(number)}; var sCode by remember{mutableStateOf(salonCode)}
   AlertDialog(onDismissRequest={if(salon.isNotBlank())setup=false},title={Text("Salon Setup")},text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Enter the salon name and WhatsApp number from the shop poster.",color=Color.Gray);OutlinedTextField(sName,{sName=it},label={Text("Salon name")});OutlinedTextField(sNum,{sNum=it},label={Text("Salon WhatsApp e.g. 063...")});OutlinedTextField(sCode,{sCode=it.uppercase().filter{c->c.isLetterOrDigit()}},label={Text("Salon code from shop")})}},confirmButton={Button(onClick={if(sName.isNotBlank()&&sNum.isNotBlank()){salon=sName.trim();number=sNum.trim();salonCode=sCode.trim();prefs.edit().putString("salon",salon).putString("number",number).putString("code",salonCode).apply();setup=false}},colors=ButtonDefaults.buttonColors(containerColor=Gold)){Text("Save",color=Color.Black)}})
  }
 }
}
