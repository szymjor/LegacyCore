use std::{env, fs, io, path::{Path, PathBuf}, process::{Command, Stdio}, time::{Duration, SystemTime, UNIX_EPOCH}};
use std::os::windows::process::CommandExt;
use std::io::Read;
use sha2::{Digest,Sha256};

mod gui;
mod auth;
mod candidates;
use candidates::Candidates;
pub type Result<T> = std::result::Result<T, Box<dyn std::error::Error + Send + Sync>>;
const LIBRARIES: &str = include_str!("../../docs/CLIENT-LIBRARIES.txt");
const CLIENT_HASHES: &str = include_str!("../../docs/CLIENT-LIBRARIES-SHA256.txt");
const LWJGL3_HASHES: &str = include_str!("../../docs/LWJGL3-SHA256.txt");
const CREATE_NO_WINDOW: u32 = 0x08000000;

#[derive(Clone)]
pub struct Options { pub root: PathBuf, pub source: PathBuf, pub memory: u32, pub optimized: bool, pub candidates: Candidates }
fn root() -> Result<PathBuf> {
    let exe = env::current_exe()?;
    exe.ancestors().skip(1).find(|p| p.join("docs/CLIENT-LIBRARIES.txt").is_file() && (p.join("launcher/Cargo.toml").is_file() || p.join("tools").is_dir()))
        .map(Path::to_path_buf).ok_or_else(|| "Place the launcher in the LegacyCore project dist folder.".into())
}
// Reuse the pinned development cache, not the previous version's game instance.
fn cache_root(root: &Path) -> PathBuf {
    if root.join("tools").is_dir() && root.join("runtime").is_dir(){return root.to_path_buf();}
    root.parent().map(|p|p.join("LegacyCore-0.4.0")).unwrap_or_else(||root.to_path_buf())
}
fn default_source() -> PathBuf { env::var_os("APPDATA").map(PathBuf::from).unwrap_or_default().join("PrismLauncher") }
fn copy_missing(src: &Path, dst: &Path) -> Result<()> {
    if dst.is_file() { return Ok(()); }
    if !src.is_file() { return Err(format!("Missing local file: {}",src.display()).into()); }
    fs::create_dir_all(dst.parent().ok_or("Invalid destination")?)?;
    let temp = dst.with_extension("partial");
    fs::copy(src, &temp)?;
    fs::rename(temp, dst)?;
    Ok(())
}
fn valid_hash(hash: &str) -> bool { hash.len() == 40 && hash.bytes().all(|b| b.is_ascii_hexdigit()) }
fn safe_dll(name: &str) -> bool { name.ends_with(".dll") && !name.starts_with('.') && name.bytes().all(|b| b.is_ascii_alphanumeric() || b"._-".contains(&b)) }
fn verify_pinned_jar(path: &Path, relative: &str, manifest: &str) -> Result<()> {
    let expected=manifest.lines().filter_map(|line|line.split_once(' ')).find(|(_,name)|*name==relative)
        .map(|(hash,_)|hash.trim()).ok_or_else(||format!("Missing artifact hash: {relative}"))?;
    let actual=Sha256::digest(fs::read(path)?).iter().map(|b|format!("{b:02x}")).collect::<String>();
    if actual!=expected{return Err(format!("Artifact checksum mismatch: {relative}").into());}
    Ok(())
}
fn extract_natives(jar: &Path, natives: &Path) -> Result<()> {
    let mut zip=zip::ZipArchive::new(fs::File::open(jar)?)?;
    for i in 0..zip.len() {
        let mut entry=zip.by_index(i)?;
        let name=entry.name()?.rsplit('/').next().unwrap_or_default().to_owned();
        if !safe_dll(&name) { continue; }
        let dst=natives.join(name);
        if !dst.is_file() {
            let temp=dst.with_extension("partial");
            io::copy(&mut entry,&mut fs::File::create(&temp)?)?;
            fs::rename(temp,dst)?;
        } else {
            let mut expected=Vec::new();
            entry.read_to_end(&mut expected)?;
            if Sha256::digest(&expected)!=Sha256::digest(fs::read(&dst)?){
                return Err(format!("Native cache checksum mismatch: {}",dst.display()).into());
            }
        }
    }
    Ok(())
}
struct Prepared { java: PathBuf, loader: PathBuf, assets: PathBuf, natives: PathBuf, classpath: std::ffi::OsString, compat: PathBuf, log4j_compat: Option<PathBuf> }
fn prepare(options: &Options) -> Result<Prepared> { prepare_at(options, &cache_root(&options.root).join("runtime")) }
fn prepare_at(options: &Options, runtime: &Path) -> Result<Prepared> {
    let root=&options.root;
    let cache=cache_root(root);
    let libs=runtime.join("libraries");
    let assets=runtime.join("assets");
    let natives=runtime.join("natives-lwjgl3");
    fs::create_dir_all(&natives)?;
    let loader=root.join("dist/legacycore-loader-0.5.0.jar");
    if !loader.is_file() { return Err("Build the LegacyCore loader first.".into()); }
    let jdks: Vec<_>=fs::read_dir(cache.join("tools/jdk"))?.filter_map(|e|e.ok()).map(|e|e.path().join("bin/java.exe")).filter(|p|p.is_file()).collect();
    if jdks.len()!=1 { return Err("Expected exactly one local Java 25 JDK under tools/jdk.".into()); }
    let java=jdks[0].clone();
    let version=Command::new(&java).arg("-version").creation_flags(CREATE_NO_WINDOW).output()?;
    let text=String::from_utf8_lossy(&version.stderr);
    if !version.status.success() || !text.contains("version \"25.") { return Err("Local runtime is not Java 25.".into()); }
    let mut cp=Vec::new();
    for relative in LIBRARIES.lines().map(str::trim).filter(|s| !s.is_empty()) {
        // Historical LWJGL 2 artifacts are reference-only, never imported for normal launches.
        if relative.starts_with("org/lwjgl/") { continue; }
        let dst=libs.join(relative);
        copy_missing(&options.source.join("libraries").join(relative), &dst)?;
        verify_pinned_jar(&dst,relative,CLIENT_HASHES)?;
        if relative.contains("natives-windows") { extract_natives(&dst,&natives)?; } else if !options.candidates.replaces(relative) {cp.push(dst);}
    }
    cp.extend(options.candidates.paths(root)?);
    let log4j_compat=if options.candidates.log4j {
        let agent=root.join("dist/legacycore-log4j-compat.jar");
        if !agent.is_file(){return Err("Build the Log4j compatibility agent first.".into());}
        Some(agent)
    } else {None};
    let compat={
        let agent=root.join("dist/legacycore-lwjgl3-compat.jar");
        if !agent.is_file(){return Err("Build the LWJGL 3 compatibility agent first.".into());}
        for line in LWJGL3_HASHES.lines().filter(|s|!s.trim().is_empty()) {
            let (name,hash)=line.split_once(' ').ok_or("Invalid LWJGL 3 manifest")?;
            let path=cache.join("tools/lwjgl3").join(name);
            let digest=Sha256::digest(fs::read(&path).map_err(|e|format!("Missing LWJGL 3 artifact {}: {e}",path.display()))?);
            if digest.iter().map(|b|format!("{b:02x}")).collect::<String>()!=hash.trim().to_ascii_lowercase(){return Err(format!("LWJGL 3 artifact checksum mismatch: {name}").into());}
            cp.push(path);
        }
        agent
    };
    let index=assets.join("indexes/1.8.json");
    copy_missing(&options.source.join("assets/indexes/1.8.json"), &index)?;
    let manifest:serde_json::Value=serde_json::from_reader(fs::File::open(index)?)?;
    let objects=manifest["objects"].as_object().ok_or("Invalid asset index")?;
    for obj in objects.values() {
        let hash=obj["hash"].as_str().filter(|s|valid_hash(s)).ok_or("Invalid asset hash")?;
        let rel=PathBuf::from("objects").join(&hash[..2]).join(hash);
        let dst=assets.join(&rel);
        copy_missing(&options.source.join("assets").join(rel), &dst)?;
        if let Some(size)=obj["size"].as_u64() { if fs::metadata(&dst)?.len()!=size {return Err(format!("Invalid asset size: {hash}").into());} }
    }
    Ok(Prepared{java,loader,assets,natives,classpath:env::join_paths(cp)?,compat,log4j_compat})
}
fn valid_jvm_arg(arg:&str)->bool {
    if arg.starts_with("-XX:+IgnoreUnrecognizedVMOptions") || arg.starts_with("-XX:OnError=") || arg.starts_with("-XX:OnOutOfMemoryError=") {return false;}
    if arg.starts_with("-D") {
        let key=arg[2..].split('=').next().unwrap_or_default();
        return !key.is_empty() && !matches!(key,"java.class.path"|"java.library.path"|"java.system.class.loader"|"legacycore.clientOptimizations") && !key.starts_with("org.lwjgl.librarypath");
    }
    arg.starts_with("-XX:") || arg.starts_with("-Xss") || arg.starts_with("-Xlog:") || arg=="-ea" || arg=="-da"
}
fn jvm_args(options:&Options)->Result<Vec<String>> {
    let file=options.root.join("jvm-args.txt");
    let text=match fs::read_to_string(file){Ok(v)=>v,Err(e) if e.kind()==io::ErrorKind::NotFound=>String::new(),Err(e)=>return Err(e.into())};
    let args:Vec<_>=text.lines().map(str::trim).filter(|s|!s.is_empty()&&!s.starts_with('#')).map(str::to_owned).collect();
    for arg in &args{if !valid_jvm_arg(arg){return Err(format!("Not an allowed extra JVM argument: {arg}. JVM memory/classpath/agents are managed by LegacyCore.").into());}}
    Ok(args)
}
fn validate_jvm(java:&Path,options:&Options,args:&[String])->Result<()> {
    let out=Command::new(java).creation_flags(CREATE_NO_WINDOW).args(["--enable-native-access=ALL-UNNAMED","--add-opens=java.base/java.nio=ALL-UNNAMED","-Xms512m"]).arg(format!("-Xmx{}m",options.memory)).args(args).arg("-version").output()?;
    let stderr=String::from_utf8_lossy(&out.stderr);
    if !out.status.success()||stderr.contains("Ignoring option")||stderr.contains("Unrecognized VM option"){return Err(format!("Java 25 rejected or ignored JVM options: {stderr}").into());}
    Ok(())
}
fn timestamp() -> u128 { SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_millis() }
pub fn launch(options: Options, smoke: bool) -> Result<String> { launch_session(options,smoke,None) }
pub fn online(options: Options) -> Result<String> {
    options.candidates.require_original_for_online()?;
    let account=auth::sign_in(&options.root)?;
    launch_session(options,false,Some(account))
}
fn redact_pipe(pipe:impl Read+Send+'static, path:PathBuf, token:String)->std::thread::JoinHandle<Result<()>>{
    std::thread::spawn(move||{
        use std::io::{BufRead,Write};
        let mut reader=std::io::BufReader::new(pipe);
        let mut file=fs::File::create(path)?;
        let mut line=Vec::new();
        loop{line.clear();if reader.read_until(b'\n',&mut line)?==0{break;}
            file.write_all(String::from_utf8_lossy(&line).replace(&token,"[REDACTED]").as_bytes())?;
            file.flush()?;
        }
        Ok(())
    })
}
fn launch_session(options: Options, smoke: bool, account:Option<auth::Account>) -> Result<String> {
    if !(512..=16384).contains(&options.memory) {return Err("Memory must be between 512 and 16384 MiB.".into());}
    if account.is_some() { options.candidates.require_original_for_online()?; }
    let p=prepare(&options)?;
    let extras=if account.is_some(){Vec::new()}else{jvm_args(&options)?}; validate_jvm(&p.java,&options,&extras)?;
    let mut candidate_instance=options.candidates.local_instance(smoke); if smoke {candidate_instance.push_str("-lwjgl3");}
    let game=options.root.join(if account.is_some(){if smoke {"build/auth-transport-smoke"}else{"instance-online"}} else if options.candidates.enabled(){&candidate_instance} else if smoke {"build/rust-launcher-smoke-lwjgl3"} else {"instance"});
    let mods=game.join("legacycore-mods");
    let logs=game.join("launcher-logs");
    fs::create_dir_all(&mods)?; fs::create_dir_all(&logs)?;
    if account.is_some() && !smoke && fs::read_dir(&mods)?.next().is_some(){
        return Err("Online test instance must not contain third-party mods. Move them out of instance-online/legacycore-mods.".into());
    }
    if smoke {fs::copy(options.root.join("dist/frame-metrics.jar"),mods.join("frame-metrics.jar"))?;}
    let id=timestamp();
    let out=logs.join(format!("{id}.log"));
    let err=logs.join(format!("{id}.err.log"));
    let mut cmd=Command::new(p.java);
    if let Some(agent)=p.log4j_compat { cmd.arg(format!("-javaagent:{}",agent.display())); }
    cmd.current_dir(&game).creation_flags(CREATE_NO_WINDOW)
       .args(["--enable-native-access=ALL-UNNAMED","--add-opens=java.base/java.nio=ALL-UNNAMED","-Xms512m"])
       .arg(format!("-Xmx{}m",options.memory))
       .arg(format!("-javaagent:{}={}",p.loader.display(),game.display()))
       .arg(format!("-Djava.library.path={}",p.natives.display()))
       .arg(format!("-Dlegacycore.clientOptimizations={}",options.optimized))
       .arg("-Dlegacycore.guardIntegratedShutdown=true")
       .arg(format!("-javaagent:{}",p.compat.display()));
    cmd.args(extras).arg(format!("-XX:ErrorFile={}",logs.join(format!("{id}.hs_err_pid%p.log")).display()));
    let online=account.is_some();
    if online{
        cmd.env_remove("JAVA_TOOL_OPTIONS").env_remove("_JAVA_OPTIONS").env_remove("JDK_JAVA_OPTIONS")
            .args(["-XX:-CreateCoredumpOnCrash","-XX:-HeapDumpOnOutOfMemoryError"])
            .arg(format!("-Dlog4j.configurationFile={}",options.root.join("docs/ONLINE-LOG4J.xml").display()));
        let mut cp=env::split_paths(&p.classpath).collect::<Vec<_>>();cp.push(p.loader);
        cmd.arg("-cp").arg(env::join_paths(cp)?).arg("dev.legacycore.bootstrap.AuthenticatedGameMain");
    }else{
        cmd.arg("-cp").arg(p.classpath).args(["net.minecraft.client.main.Main","--username","LegacyCoreTest","--uuid","00000000000000000000000000000000","--accessToken","0","--userType","legacy"]);
    }
    cmd.args(["--version","1.8.9","--gameDir"]).arg(&game).arg("--assetsDir").arg(p.assets)
        .args(["--assetIndex","1.8","--userProperties","{}","--width","960","--height","540"]);
    if online{cmd.stdin(Stdio::piped()).stdout(Stdio::piped()).stderr(Stdio::piped());}
    else{cmd.stdout(Stdio::from(fs::File::create(&out)?)).stderr(Stdio::from(fs::File::create(&err)?));}
    let mut child=cmd.spawn()?;
    let mut readers=Vec::new();
    if let Some(account)=account{
        use std::io::Write;
        readers.push(redact_pipe(child.stdout.take().ok_or("Missing output pipe")?,out.clone(),account.token.clone()));
        readers.push(redact_pipe(child.stderr.take().ok_or("Missing error pipe")?,err.clone(),account.token.clone()));
        let input=child.stdin.take().ok_or("Missing authentication pipe")?;
        if writeln!(&input,"{}\n{}\n{}",account.name,account.uuid,account.token).is_err(){let _=child.kill();let _=child.wait();return Err("Failed to deliver the session to Java.".into());}
    }
    if smoke {
        // Observe actual frame hooks, then stop only the isolated test child.
        for _ in 0..60 {
            if let Some(status)=child.try_wait()? {return Err(format!("Game exited before frame validation: {status}; {}",err.display()).into());}
            if fs::read_to_string(&err).unwrap_or_default().contains("Frame window: 240 intervals") {
                if !fs::read_to_string(&out).unwrap_or_default().contains("LegacyCore LWJGL 3 backend:"){child.kill()?;child.wait()?;return Err("Expected LWJGL 3 backend log was absent".into());}
                child.kill()?; child.wait()?;
                for reader in readers{reader.join().map_err(|_|"Log worker failed")??;}
                return Ok(format!("PASS: Java 25 game startup and 240-frame window; {}",err.display()));
            }
            std::thread::sleep(Duration::from_secs(1));
        }
        child.kill()?; child.wait()?;
        return Err(format!("Timed out waiting for actual game frames: {}",err.display()).into());
    }
    let status=child.wait()?;
    for reader in readers{reader.join().map_err(|_|"Log worker failed")??;}
    let backend="LWJGL 3";
    let code=status.code().map(|n|format!("{n} (0x{:08X})",n as u32)).unwrap_or_else(||"unknown".into());
    let output=fs::read_to_string(&out).unwrap_or_default();
    let clean_shutdown=output.contains("[Client thread/INFO]: Stopping!");
    let reported_crash=output.contains("#@!@# Game crashed!") || output.contains("---- Minecraft Crash Report ----");
    let summary=format!("Backend: {backend}\nDependencies: {}\nExit code: {code}\nProcess success: {}\nClient shutdown marker: {clean_shutdown}\nGame crash report marker: {reported_crash}\nStdout: {}\nStderr: {}\n",options.candidates.label(),status.success(),out.display(),err.display());
    fs::write(logs.join(format!("{id}.exit.txt")),summary)?;
    if !status.success(){return Err(format!("Game crashed ({backend}, {code}). See {id}.exit.txt and crash logs.").into());}
    if !clean_shutdown || reported_crash {return Err(format!("Unexpected game exit ({backend}, {code}). See {id}.exit.txt and crash logs.").into());}
    Ok(format!("Game exited normally ({backend}, {code}). Logs: {id}"))
}
fn run() -> Result<()> {
    let mut options=Options{root:root()?,source:default_source(),memory:4096,optimized:false,candidates:Candidates::default()};
    let mut args=env::args().skip(1);
    let action=args.next();
    for flag in args {
        if !matches!(action.as_deref(), Some("--prepare" | "--smoke" | "--play")) {
            return Err("Dependency flags are supported only by local prepare, smoke and play commands.".into());
        }
        match flag.as_str() {
            "--gson" => options.candidates.gson=true,
            "--jna" => options.candidates.jna=true,
            "--log4j" => options.candidates.log4j=true,
            _ => return Err(format!("Unknown argument: {flag}").into()),
        }
    }
    match action.as_deref() {
        Some("--prepare") => {prepare(&options)?; println!("PASS: local game cache prepared ({})",options.candidates.label()); Ok(())},
        Some("--import-smoke") => { let path=options.root.join("build").join(format!("import-{}",timestamp())); prepare_at(&options,&path)?; let no_source=Options{source:path.join("nonexistent-source"),..options}; prepare_at(&no_source,&path)?; println!("PASS: fresh import and repeat without source cache"); Ok(()) },
        Some("--smoke") => {println!("{}",launch(Options{optimized:true,..options},true)?);Ok(())},
        Some("--ui-smoke") => gui::run(options,true),
        Some("--validate-jvm") => {let p=prepare(&options)?;validate_jvm(&p.java,&options,&jvm_args(&options)?)?;println!("PASS: Java 25 JVM options accepted");Ok(())},
        Some("--online-play") => {println!("{}",online(options)?);Ok(())},
        Some("--auth-network-check") => {auth::network_check()?;println!("PASS: Microsoft HTTPS discovery");Ok(())},
        Some("--auth-check") => {let account=auth::sign_in(&options.root)?;println!("PASS: verified Minecraft Java profile: {}",account.name);Ok(())},
        Some("--auth-transport-smoke") => {println!("{}",launch_session(Options{optimized:true,..options},true,Some(auth::Account{name:"LegacyCoreTest".into(),uuid:"00000000000000000000000000000000".into(),token:"LEGACYCORE_SYNTHETIC_TEST_TOKEN".into()}))?);Ok(())},
        Some("--play") => {println!("{}",launch(options,false)?);Ok(())},
        None => gui::run(options,false),
        _ => Err("Usage: legacycore-launcher [--prepare | --import-smoke | --smoke | --validate-jvm | --ui-smoke | --play | --online-play | --auth-network-check | --auth-check | --auth-transport-smoke]".into()),
    }
}
fn main(){ if let Err(e)=run(){eprintln!("LegacyCore: {e}");std::process::exit(1);} }
#[cfg(test)] mod tests { use super::*; #[test] fn validate_paths(){assert!(safe_dll("lwjgl64.dll")); assert!(!safe_dll("../evil.dll"));assert!(!safe_dll("..\\evil.dll"));assert!(!valid_hash("../evil"));assert!(valid_hash("0123456789012345678901234567890123456789")); assert!(valid_jvm_arg("-XX:+UseG1GC"));assert!(valid_jvm_arg("-Dlegacycore.profileChunks=true"));assert!(!valid_jvm_arg("-javaagent:extra.jar"));assert!(!valid_jvm_arg("-XX:+IgnoreUnrecognizedVMOptions"));assert!(!valid_jvm_arg("-Xmx8g"));} }













