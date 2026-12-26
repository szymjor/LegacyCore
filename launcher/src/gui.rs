//! Minimal native Windows front end. Game preparation and process control are pure Rust.
use crate::{Options,Result,launch,online};
use std::{cell::RefCell, path::PathBuf, ptr::null_mut, sync::mpsc::{self,Receiver}};
use windows_sys::Win32::{Foundation::*, Graphics::Gdi::{GetStockObject,DEFAULT_GUI_FONT},System::LibraryLoader::GetModuleHandleW,UI::WindowsAndMessaging::*};
const PLAY:usize=101; const LOGS:usize=102; const ONLINE:usize=103; const ONLINE_LOGS:usize=104;
struct State { options:Options,source:HWND,memory:HWND,opt:HWND,gson:HWND,jna:HWND,log4j:HWND,status:HWND,play:HWND,online:HWND,rx:Option<Receiver<String>> }
thread_local! { static STATE:RefCell<Option<State>>=const{RefCell::new(None)}; }
fn wide(s:&str)->Vec<u16>{s.encode_utf16().chain([0]).collect()}
fn text(hwnd:HWND)->String{unsafe{let n=GetWindowTextLengthW(hwnd);let mut b=vec![0u16;n.max(0) as usize+1];let len=GetWindowTextW(hwnd,b.as_mut_ptr(),b.len() as i32);String::from_utf16_lossy(&b[..len.max(0) as usize])}}
fn set(hwnd:HWND,s:&str){unsafe{SetWindowTextW(hwnd,wide(s).as_ptr());}}
fn control(parent:HWND,class:&str,label:&str,style:u32,x:i32,y:i32,w:i32,h:i32,id:usize)->HWND{unsafe{
    let hwnd=CreateWindowExW(0,wide(class).as_ptr(),wide(label).as_ptr(),WS_CHILD|WS_VISIBLE|style,x,y,w,h,parent,id as HMENU,GetModuleHandleW(std::ptr::null()),null_mut());
    if !hwnd.is_null(){SendMessageW(hwnd,WM_SETFONT,GetStockObject(DEFAULT_GUI_FONT) as usize,1);}
    hwnd
}}
unsafe extern "system" fn wndproc(hwnd:HWND,msg:u32,wparam:WPARAM,lparam:LPARAM)->LRESULT{
    match msg {
        WM_COMMAND=>{let id=wparam&0xffff;
            STATE.with(|slot|if let Some(s)=slot.borrow_mut().as_mut(){match id{
                PLAY | ONLINE if s.rx.is_none()=>{
                    let memory=match text(s.memory).parse::<u32>(){Ok(n) if (512..=16384).contains(&n)=>n,_=>{set(s.status,"Enter a memory value between 512 and 16384 MiB.");return;}};
                    let mut opts=s.options.clone(); opts.source=PathBuf::from(text(s.source));opts.memory=memory;opts.optimized=unsafe{SendMessageW(s.opt,0x00F0,0,0)}==1;
                    opts.candidates.gson=unsafe{SendMessageW(s.gson,0x00F0,0,0)}==1;
                    opts.candidates.jna=unsafe{SendMessageW(s.jna,0x00F0,0,0)}==1;
                    opts.candidates.log4j=unsafe{SendMessageW(s.log4j,0x00F0,0,0)}==1;
                    if id==ONLINE {if let Err(e)=opts.candidates.require_original_for_online(){set(s.status,&e.to_string());return;}}
                    let (tx,rx)=mpsc::channel();s.rx=Some(rx);let is_online=id==ONLINE;set(s.play,"Busy");set(s.online,"Busy");set(s.status,if is_online{"Signing in through your default browser. Return here after signing in."}else{"Preparing and running local instance."});
                    std::thread::spawn(move||{let message=match if is_online{online(opts)}else{launch(opts,false)}{Ok(s)=>s,Err(e)=>format!("Launch failed: {e}")};let _=tx.send(message);});
                }
                LOGS | ONLINE_LOGS=>{let selection=crate::Candidates{gson:unsafe{SendMessageW(s.gson,0x00F0,0,0)}==1,jna:unsafe{SendMessageW(s.jna,0x00F0,0,0)}==1,log4j:unsafe{SendMessageW(s.log4j,0x00F0,0,0)}==1};let path=s.options.root.join(if id==ONLINE_LOGS{"instance-online".into()}else{selection.local_instance(false)}).join("launcher-logs");if !path.is_dir(){set(s.status,"No game logs yet.");}else{let _=std::process::Command::new("explorer.exe").arg(path).spawn();}}
                _=>{}
            }});0}
        WM_TIMER=>{STATE.with(|slot|if let Some(s)=slot.borrow_mut().as_mut(){if let Some(rx)=&s.rx{match rx.try_recv(){Ok(msg)=>{set(s.status,&msg);set(s.play,"Play locally");set(s.online,"Microsoft sign-in and play");s.rx=None;},Err(mpsc::TryRecvError::Disconnected)=>{set(s.status,"Launcher worker ended unexpectedly.");set(s.play,"Play locally");set(s.online,"Microsoft sign-in and play");s.rx=None;},_=>{}}}});0}
        WM_CLOSE=>{unsafe{DestroyWindow(hwnd)};0}
        WM_DESTROY=>{unsafe{PostQuitMessage(0)};0}
        _=>unsafe{DefWindowProcW(hwnd,msg,wparam,lparam)},
    }
}
pub fn run(options:Options,smoke:bool)->Result<()>{unsafe{
    let instance=GetModuleHandleW(std::ptr::null());
    let class=wide("LegacyCoreLauncher04");
    let wc=WNDCLASSW{lpfnWndProc:Some(wndproc),hInstance:instance,lpszClassName:class.as_ptr(),hCursor:LoadCursorW(null_mut(),IDC_ARROW),hbrBackground:6usize as _,..std::mem::zeroed()};
    if RegisterClassW(&wc)==0{return Err(std::io::Error::last_os_error().into());}
    let hwnd=CreateWindowExW(0,class.as_ptr(),wide("LegacyCore Launcher 0.4.0").as_ptr(),WS_OVERLAPPED|WS_CAPTION|WS_SYSMENU|WS_MINIMIZEBOX,CW_USEDEFAULT,CW_USEDEFAULT,680,565,null_mut(),null_mut(),instance,null_mut());
    if hwnd.is_null(){return Err(std::io::Error::last_os_error().into());}
    control(hwnd,"STATIC","LegacyCore / Minecraft 1.8.9",0,24,20,600,26,0);
    control(hwnd,"STATIC","Java 25 LTS | LWJGL 3.4.3 | Local and online modes",0,24,53,620,28,0);
    control(hwnd,"STATIC","Existing game cache (needed for the first import)",0,24,93,620,22,0);
    let source=control(hwnd,"EDIT",&options.source.to_string_lossy(),WS_BORDER|WS_TABSTOP|ES_AUTOHSCROLL as u32,24,120,610,27,0);
    control(hwnd,"STATIC","Memory (MiB)",0,24,169,130,24,0);
    let memory=control(hwnd,"EDIT","4096",WS_BORDER|WS_TABSTOP|ES_NUMBER as u32,158,166,90,27,0);
    let opt=control(hwnd,"BUTTON","Enable experimental client optimizations",WS_TABSTOP|0x00000003,270,166,364,27,0);
    control(hwnd,"STATIC","Experimental dependencies (local test instances only)",0,24,235,610,22,0);
    let gson=control(hwnd,"BUTTON","Gson 2.15.0",WS_TABSTOP|0x00000003,24,260,280,27,0);
    let jna=control(hwnd,"BUTTON","JNA / JNA-platform 5.19.1",WS_TABSTOP|0x00000003,342,260,292,27,0);
    let log4j=control(hwnd,"BUTTON","Log4j 2.26.1",WS_TABSTOP|0x00000003,24,290,280,27,0);
    let play=control(hwnd,"BUTTON","Play locally",WS_TABSTOP|0x00000001,24,331,292,40,PLAY);
    let online=control(hwnd,"BUTTON","Microsoft sign-in and play",WS_TABSTOP,342,331,292,40,ONLINE);
    let logs=control(hwnd,"BUTTON","Local logs",WS_TABSTOP,24,384,292,32,LOGS);
    let online_logs=control(hwnd,"BUTTON","Online logs",WS_TABSTOP,342,384,292,32,ONLINE_LOGS);
    let status=control(hwnd,"STATIC","Online mode requires your own registered Microsoft Client ID. See docs/MICROSOFT-LOGIN.md.",0,24,432,610,65,0);
    if [source,memory,opt,gson,jna,log4j,play,online,logs,online_logs,status].iter().any(|h|h.is_null()){DestroyWindow(hwnd);return Err("Could not create launcher controls".into());}
    STATE.with(|slot|*slot.borrow_mut()=Some(State{options,source,memory,opt,gson,jna,log4j,status,play,online,rx:None}));
    if smoke {DestroyWindow(hwnd);return Ok(());}
    SetTimer(hwnd,1,400,None);ShowWindow(hwnd,SW_SHOW);let mut msg:MSG=std::mem::zeroed();
    loop {let result=GetMessageW(&mut msg,null_mut(),0,0);if result==0{break;}if result<0{return Err(std::io::Error::last_os_error().into());}TranslateMessage(&msg);DispatchMessageW(&msg);}
    Ok(())
}}



