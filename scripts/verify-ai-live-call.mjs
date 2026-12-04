/** Exercises the same Google Live SDK and backend tool bridge as the Angular client.
 * Run with ESHOP_TEST_ADMIN_USERNAME/PASSWORD; no credentials enter the report.
 */
import {writeFile} from 'node:fs/promises';
import {resolve} from 'node:path';
import {pathToFileURL} from 'node:url';
const {GoogleGenAI}=await import(pathToFileURL(process.env.ESHOP_GOOGLE_SDK_PATH||resolve('../Order_Shop_Frontend/node_modules/@google/genai/dist/node/index.mjs')).href);
const base=process.env.ESHOP_TEST_BASE||'http://localhost:8080';
const report={turns:[],audioChunks:0};
let bearer,backend,session,turn;
async function request(path,body){
 const response=await fetch(base+path,{method:'POST',headers:{'Content-Type':'application/json',...(bearer?{Authorization:'Bearer '+bearer}:{})},body:JSON.stringify(body)});
 if(!response.ok)throw new Error('Backend HTTP '+response.status+' '+path.replace(/sessions\/[^/]+/,'sessions/[id]'));
 return response.json();
}
try{
 const login=await request('/api/v1/public/email/username/login',{CriteriaValue:process.env.ESHOP_TEST_ADMIN_USERNAME,Password:process.env.ESHOP_TEST_ADMIN_PASSWORD});
 bearer=login.access_token;if(!bearer)throw new Error('No signed-in token');
 backend=await request('/api/ai/voice/sessions',{language:'en',mode:'ADMIN'});
 const ai=new GoogleGenAI({apiKey:backend.token,httpOptions:{apiVersion:'v1alpha'}});
 let setupResolve;const setup=new Promise(resolve=>setupResolve=resolve);
 session=await ai.live.connect({model:backend.model,config:backend.config,callbacks:{
  onmessage:async message=>{
   if(message.setupComplete)setupResolve();
   if(message.serverContent?.outputTranscription?.text&&turn)turn.transcript+=message.serverContent.outputTranscription.text;
   for(const part of message.serverContent?.modelTurn?.parts||[])if(part.inlineData?.mimeType?.startsWith('audio/'))report.audioChunks++;
   for(const call of message.toolCall?.functionCalls||[]){
    if(!turn)continue;
    try{
     const response=await request(`/api/ai/voice/sessions/${backend.session.sessionId}/tools`,{callId:call.id,name:call.name,arguments:call.args||{}});
     const model=response.modelResult;
     turn.tools.push({name:call.name,status:model.status,errorCode:model.errorCode||null});
     const text=JSON.stringify(model.data);
     if(text?.includes('Astronaut Explorer Figure'))turn.hasLiveProductName=true;
     session.sendToolResponse({functionResponses:[{id:call.id,name:call.name,response:model}]});
    }catch(error){turn.tools.push({name:call.name,status:'FAILURE'});session.sendToolResponse({functionResponses:[{id:call.id,name:call.name,response:{status:'FAILURE',message:'Verification request failed'}}]});}
   }
   if(message.serverContent?.turnComplete&&turn)turn.resolve();
  },
  onerror:()=>{if(turn)turn.reject(new Error('Google Live connection failed'));},
  onclose:()=>{if(turn)turn.reject(new Error('Google Live connection closed'));},
 }});
 await Promise.race([setup,new Promise((_,reject)=>setTimeout(()=>reject(new Error('Google setup timeout')),15000))]);
 await request(`/api/ai/voice/sessions/${backend.session.sessionId}/connected`,{});
 for(const question of ['Read the names and prices of the products currently in E-Shop. Fetch live data.','Show my orders and payments together. Fetch current records.']){
  const result={question,transcript:'',tools:[]};
  const done=new Promise((resolve,reject)=>{turn={...result,resolve,reject};});
  session.sendClientContent({turns:[{role:'user',parts:[{text:question}]}],turnComplete:true});
  await Promise.race([done,new Promise((_,reject)=>setTimeout(()=>reject(new Error('Live turn timed out')),60000))]);
  report.turns.push({question:turn.question,transcript:turn.transcript,tools:turn.tools,hasLiveProductName:!!turn.hasLiveProductName});
  turn=null;
 }
 report.passed=report.turns.every(t=>t.tools.some(x=>x.status==='SUCCESS'))&&report.audioChunks>0;
}catch(error){report.passed=false;report.error=error.message;}
finally{
 turn=null;
 try{session?.close();}catch{}
 if(backend?.session?.sessionId)try{await request(`/api/ai/voice/sessions/${backend.session.sessionId}/end`,{});}catch{}
 await writeFile('.local/test-reports/ai-google-live-integration.json',JSON.stringify(report,null,2));
 console.log(JSON.stringify({passed:report.passed,audioChunks:report.audioChunks,turns:report.turns.map(t=>({tools:t.tools,hasLiveProductName:t.hasLiveProductName})),error:report.error}));
 process.exit(report.passed?0:1);
}
