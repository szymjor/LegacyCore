use crate::Result;
use serde_json::{Value,json};
use sha2::{Digest,Sha256};
use std::{io::{Read,Write},net::TcpListener,path::Path,ptr::{null,null_mut},time::{Duration,Instant}};
use windows_sys::Win32::{Networking::WinHttp::*,Security::Cryptography::{BCryptGenRandom,BCRYPT_USE_SYSTEM_PREFERRED_RNG},UI::Shell::ShellExecuteW};

pub struct Account { pub name:String, pub uuid:String, pub token:String }
fn wide(s:&str)->Vec<u16>{s.encode_utf16().chain([0]).collect()}
fn encoded(s:&str)->String{
    let mut output=String::new();
    for b in s.bytes(){if b.is_ascii_alphanumeric()||b"-._~".contains(&b){output.push(b as char)}else{output.push_str(&format!("%{b:02X}"))}}
    output
}
fn decode(s:&str)->Option<String>{
    let mut bytes=Vec::new();let mut iter=s.bytes();
    while let Some(b)=iter.next(){bytes.push(match b{b'+'=>b' ',b'%'=>{let a=(iter.next()? as char).to_digit(16)?;let b=(iter.next()? as char).to_digit(16)?;(a*16+b) as u8},_=>b});}
    String::from_utf8(bytes).ok()
}
fn base64url(bytes:&[u8])->String{
    const ALPHABET:&[u8]=b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    let mut out=String::new();let mut acc=0u32;let mut bits=0;
    for &b in bytes{acc=(acc<<8)|b as u32;bits+=8;while bits>=6{bits-=6;out.push(ALPHABET[((acc>>bits)&63)as usize]as char);}}
    if bits>0{out.push(ALPHABET[((acc<<(6-bits))&63)as usize]as char);}out
}
fn random()->Result<String>{
    let mut b=[0u8;32];
    if unsafe{BCryptGenRandom(null_mut(),b.as_mut_ptr(),32,BCRYPT_USE_SYSTEM_PREFERRED_RNG)}!=0{return Err("Windows secure random generator failed.".into());}
    Ok(base64url(&b))
}
fn valid_id(id:&str)->bool{
    id.len()==36&&id.bytes().enumerate().all(|(i,b)|if [8,13,18,23].contains(&i){b==b'-'}else{b.is_ascii_hexdigit()})&&id!="00000000-0000-0000-0000-000000000000"
}
fn form(pairs:&[(&str,&str)])->String{pairs.iter().map(|(k,v)|format!("{}={}",encoded(k),encoded(v))).collect::<Vec<_>>().join("&")}
fn callback(target:&str,state:&str)->Option<Result<String>>{
    let (path,query)=target.split_once('?')?;if path!="/"{return None;}
    let mut params=std::collections::HashMap::new();
    for pair in query.split('&'){let (k,v)=pair.split_once('=')?;if params.insert(decode(k)?,decode(v)?).is_some(){return None;}}
    if params.get("state")?.as_str()!=state{return None;}
    if params.contains_key("error"){return Some(Err("Microsoft sign-in was declined or cancelled.".into()));}
    let code=params.remove("code")?;if code.is_empty()||code.len()>16000{return None;}
    Some(Ok(code))
}
fn browser(url:&str)->Result<()>{
    let code=unsafe{ShellExecuteW(null_mut(),wide("open").as_ptr(),wide(url).as_ptr(),null(),null(),1)} as usize;
    if code>32{return Ok(());}
    // Some Windows installations lack a registered HTTPS handler. Try existing
    // browsers at conventional installation paths; never use a shell command.
    let mut roots=Vec::new();
    for var in ["LOCALAPPDATA","ProgramFiles","ProgramFiles(x86)"]{
        if let Some(path)=std::env::var_os(var){roots.push(std::path::PathBuf::from(path));}
    }
    if let Some(home)=std::env::var_os("USERPROFILE"){roots.push(std::path::PathBuf::from(home).join("AppData/Local"));}
    for root in roots{
        for browser in ["Thorium/Application/thorium.exe","Google/Chrome/Application/chrome.exe","Microsoft/Edge/Application/msedge.exe","Mozilla Firefox/firefox.exe","BraveSoftware/Brave-Browser/Application/brave.exe"]{
            let path=root.join(browser);
            if path.is_file()&&std::process::Command::new(path).arg(url).spawn().is_ok(){return Ok(());}
        }
    }
    Err(format!("Could not open a local browser (Windows ShellExecute error {code}). Set a default HTTPS browser in Windows and retry.").into())
}
fn loopback()->Result<Vec<TcpListener>>{
    let ipv4=TcpListener::bind("127.0.0.1:0")?;
    let port=ipv4.local_addr()?.port();
    let mut listeners=vec![ipv4];
    // Browsers can prefer IPv6 for localhost. IPv4 remains available if IPv6
    // is disabled or this port is already occupied on the IPv6 loopback.
    if let Ok(ipv6)=TcpListener::bind(("::1",port)){listeners.push(ipv6);}
    for listener in &listeners{listener.set_nonblocking(true)?;}
    Ok(listeners)
}
fn await_code(listeners:Vec<TcpListener>,state:&str)->Result<String>{
    let deadline=Instant::now()+Duration::from_secs(300);
    while Instant::now()<deadline{
        for listener in &listeners{
            match listener.accept(){
                Ok((mut stream,_))=>{
                    stream.set_read_timeout(Some(Duration::from_secs(2)))?;stream.set_write_timeout(Some(Duration::from_secs(2)))?;
                    let mut data=Vec::new();let mut b=[0u8;1024];
                    while data.len()<16384 && Instant::now()<deadline{
                        match stream.read(&mut b){Ok(n) if n>0=>{data.extend_from_slice(&b[..n]);if data.windows(4).any(|w|w==b"\r\n\r\n"){break;}},_=>break}
                    }
                    let line=String::from_utf8_lossy(&data);let mut parts=line.lines().next().unwrap_or("").split_whitespace();
                    let result=if data.windows(4).any(|w|w==b"\r\n\r\n") && parts.next()==Some("GET"){parts.next().and_then(|target|callback(target,state))}else{None};
                    let (status,body)=if result.is_some(){("200 OK","Sign-in response received. Return to LegacyCore to check the result.")}else{("400 Bad Request","Invalid sign-in callback. Start Microsoft sign-in from LegacyCore and use the new browser tab.")};
                    let _=write!(stream,"HTTP/1.1 {status}\r\nContent-Type: text/plain; charset=utf-8\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\nContent-Length: {}\r\n\r\n{body}",body.len());
                    if let Some(result)=result{return result;}
                }
                Err(e) if e.kind()==std::io::ErrorKind::WouldBlock=>{},
                Err(e)=>return Err(e.into())
            }
        }
        std::thread::sleep(Duration::from_millis(100));
    }
    Err("Microsoft sign-in timed out. Start a new sign-in in LegacyCore; old localhost links are no longer valid.".into())
}
struct Handle(*mut std::ffi::c_void);
impl Handle{fn new(h:*mut std::ffi::c_void)->Result<Self>{if h.is_null(){Err("Windows HTTPS connection failed.".into())}else{Ok(Self(h))}}}
impl Drop for Handle{fn drop(&mut self){unsafe{WinHttpCloseHandle(self.0);}}}
trait Transport{fn request(&self,host:&str,path:&str,body:Option<(&str,&str)>,bearer:Option<&str>)->Result<(u32,Value)>;}
struct Https;
impl Transport for Https{
    fn request(&self,host:&str,path:&str,body:Option<(&str,&str)>,bearer:Option<&str>)->Result<(u32,Value)>{unsafe{
        let session=Handle::new(WinHttpOpen(wide("LegacyCore/0.4.0").as_ptr(),WINHTTP_ACCESS_TYPE_DEFAULT_PROXY,null(),null(),0))?;
        let check=|ok:i32|->Result<()>{if ok==0{Err("Windows HTTPS request failed; check your connection.".into())}else{Ok(())}};
        check(WinHttpSetTimeouts(session.0,15000,15000,15000,30000))?;
        let conn=Handle::new(WinHttpConnect(session.0,wide(host).as_ptr(),443,0))?;
        let req=Handle::new(WinHttpOpenRequest(conn.0,wide(if body.is_some(){"POST"}else{"GET"}).as_ptr(),wide(path).as_ptr(),null(),null(),null(),WINHTTP_FLAG_SECURE))?;
        let never=WINHTTP_OPTION_REDIRECT_POLICY_NEVER;check(WinHttpSetOption(req.0,WINHTTP_OPTION_REDIRECT_POLICY,(&never as *const u32).cast(),4))?;
        let mut headers=String::from("Accept: application/json\r\n");
        if let Some((kind,_))=body{headers.push_str(&format!("Content-Type: {kind}\r\n"));}
        if host.ends_with(".xboxlive.com"){headers.push_str("x-xbl-contract-version: 1\r\n");}
        if let Some(token)=bearer{if !token.bytes().all(|b|b.is_ascii_graphic()){return Err("Invalid bearer token.".into());}headers.push_str(&format!("Authorization: Bearer {token}\r\n"));}
        let data=body.map(|(_,v)|v.as_bytes()).unwrap_or_default();
        check(WinHttpSendRequest(req.0,wide(&headers).as_ptr(),u32::MAX,data.as_ptr().cast(),data.len()as u32,data.len()as u32,0))?;
        check(WinHttpReceiveResponse(req.0,null_mut()))?;
        let mut status=0u32;let mut size=4u32;
        check(WinHttpQueryHeaders(req.0,WINHTTP_QUERY_STATUS_CODE|WINHTTP_QUERY_FLAG_NUMBER,null(),(&mut status as *mut u32).cast(),&mut size,null_mut()))?;
        let mut result=Vec::new();let mut buf=[0u8;8192];
        loop{let mut n=0;check(WinHttpReadData(req.0,buf.as_mut_ptr().cast(),buf.len()as u32,&mut n))?;if n==0{break;}if result.len()+n as usize>2*1024*1024{return Err("Authentication response exceeded the size limit.".into());}result.extend_from_slice(&buf[..n as usize]);}
        Ok((status,serde_json::from_slice(&result).unwrap_or(Value::Null)))
    }}
}
fn success((status,value):(u32,Value),stage:&str)->Result<Value>{
    if (200..300).contains(&status){return Ok(value);}
    if stage=="Minecraft Services login"&&status==403{return Err("Minecraft Services rejected this application (HTTP 403). The Client ID may require Minecraft API approval.".into());}
    Err(format!("{stage} failed (HTTP {status}).").into())
}
fn field<'a>(v:&'a Value,key:&str)->Result<&'a str>{v[key].as_str().filter(|s|!s.is_empty()&&s.len()<=16000&&s.bytes().all(|b|b.is_ascii_graphic())).ok_or_else(||format!("Authentication response missing valid {key}.").into())}
fn uhs(v:&Value)->Result<&str>{field(&v["DisplayClaims"]["xui"][0],"uhs")}
fn post(t:&impl Transport,host:&str,path:&str,body:&Value,stage:&str)->Result<Value>{success(t.request(host,path,Some(("application/json",&body.to_string())),None)?,stage)}
fn exchange(t:&impl Transport,msa:&str)->Result<Account>{
    let xbl=post(t,"user.auth.xboxlive.com","/user/authenticate",&json!({"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":format!("d={msa}")},"RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}),"Xbox sign-in")?;
    let xsts=post(t,"xsts.auth.xboxlive.com","/xsts/authorize",&json!({"Properties":{"SandboxId":"RETAIL","UserTokens":[field(&xbl,"Token")?]},"RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}),"Xbox authorization")?;
    if uhs(&xbl)?!=uhs(&xsts)?{return Err("Xbox identity mismatch.".into());}
    let mc=post(t,"api.minecraftservices.com","/authentication/login_with_xbox",&json!({"identityToken":format!("XBL3.0 x={};{}",uhs(&xsts)?,field(&xsts,"Token")?)}),"Minecraft Services login")?;
    let token=field(&mc,"access_token")?;
    let ent=success(t.request("api.minecraftservices.com","/entitlements/mcstore",None,Some(token))?,"Java entitlement check")?;
    if !ent["items"].as_array().is_some_and(|items|items.iter().any(|x|matches!(x["name"].as_str(),Some("product_minecraft"|"game_minecraft")))){return Err("Minecraft Java entitlement could not be verified.".into());}
    let profile=success(t.request("api.minecraftservices.com","/minecraft/profile",None,Some(token))?,"Minecraft profile")?;
    let name=field(&profile,"name")?;let uuid=field(&profile,"id")?;
    if !(3..=16).contains(&name.len())||!name.bytes().all(|b|b.is_ascii_alphanumeric()||b==b'_')||uuid.len()!=32||!uuid.bytes().all(|b|b.is_ascii_hexdigit()){return Err("Invalid Minecraft profile.".into());}
    Ok(Account{name:name.into(),uuid:uuid.into(),token:token.into()})
}
pub fn network_check()->Result<()>{
    let discovery=success(Https.request("login.microsoftonline.com","/consumers/v2.0/.well-known/openid-configuration",None,None)?,"Microsoft discovery")?;
    if discovery["authorization_endpoint"].as_str()!=Some("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize"){
        return Err("Unexpected Microsoft discovery endpoint.".into());
    }
    Ok(())
}
pub fn sign_in(root:&Path)->Result<Account>{
    let id=std::fs::read_to_string(root.join("msa-client-id.txt")).map_err(|_|"Set your own Microsoft Application (client) ID in msa-client-id.txt. See docs/MICROSOFT-LOGIN.md.")?;
    let id=id.trim();if !valid_id(id){return Err("Invalid Microsoft Application (client) ID in msa-client-id.txt.".into());}
    let listeners=loopback()?;
    let redirect=format!("http://localhost:{}/",listeners[0].local_addr()?.port());
    let verifier=random()?;let challenge=base64url(&Sha256::digest(verifier.as_bytes()));let state=random()?;
    let query=form(&[("client_id",id),("response_type","code"),("redirect_uri",&redirect),("scope","XboxLive.signin"),("state",&state),("code_challenge",&challenge),("code_challenge_method","S256"),("prompt","select_account")]);
    browser(&format!("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?{query}"))?;
    let code=await_code(listeners,&state)?;
    let body=form(&[("client_id",id),("grant_type","authorization_code"),("code",&code),("redirect_uri",&redirect),("code_verifier",&verifier)]);
    let msa=success(Https.request("login.microsoftonline.com","/consumers/oauth2/v2.0/token",Some(("application/x-www-form-urlencoded",&body)),None)?,"Microsoft token exchange")?;
    exchange(&Https,field(&msa,"access_token")?)
}
#[cfg(test)] mod tests{
    use super::*;
    #[test]fn pkce(){assert_eq!(base64url(&Sha256::digest(b"dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")),"E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");assert_eq!(encoded("a+b /"),"a%2Bb%20%2F");}
    #[test]fn state(){assert!(callback("/?state=bad&code=x","good").is_none());assert!(callback("/?state=good&state=good&code=x","good").is_none());assert_eq!(callback("/?state=good&code=a%2Bb","good").unwrap().unwrap(),"a+b");assert!(callback("/?state=good&error=access_denied","good").unwrap().is_err());}
    #[test]fn local_callback(){
        let listeners=loopback().unwrap();
        let endpoints:Vec<_>=listeners.iter().map(|l|l.local_addr().unwrap()).collect();
        let endpoint=*endpoints.last().unwrap();
        let worker=std::thread::spawn(move||await_code(listeners,"test-state").unwrap());
        let mut client=std::net::TcpStream::connect(endpoint).unwrap();
        client.set_read_timeout(Some(Duration::from_secs(3))).unwrap();
        client.write_all(b"GET /?state=test-state&code=synthetic HTTP/1.1\r\nHost: localhost\r\n\r\n").unwrap();
        let mut response=String::new();client.read_to_string(&mut response).unwrap();
        assert!(response.starts_with("HTTP/1.1 200 OK"));
        assert_eq!(worker.join().unwrap(),"synthetic");
    }
    struct Fake{status:u32,owned:bool}
    impl Transport for Fake{fn request(&self,_:&str,path:&str,_:Option<(&str,&str)>,_:Option<&str>)->Result<(u32,Value)>{Ok(match path{
        "/user/authenticate"|"/xsts/authorize"=>(200,json!({"Token":"test","DisplayClaims":{"xui":[{"uhs":"42"}]}})),
        "/authentication/login_with_xbox"=>(self.status,json!({"access_token":"fake-token"})),
        "/entitlements/mcstore"=>(200,if self.owned{json!({"items":[{"name":"product_minecraft"}]})}else{json!({"items":[]})}),
        "/minecraft/profile"=>(200,json!({"id":"0123456789abcdef0123456789abcdef","name":"TestPlayer"})),
        _=>panic!("Unexpected path"),
    })}}
    #[test]fn chain(){assert_eq!(exchange(&Fake{status:200,owned:true},"msa").unwrap().name,"TestPlayer");assert!(exchange(&Fake{status:403,owned:true},"msa").err().unwrap().to_string().contains("403"));assert!(exchange(&Fake{status:200,owned:false},"msa").is_err());}
}



