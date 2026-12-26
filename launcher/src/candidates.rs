//! Opt-in dependency experiments. Original artifacts remain in the local cache.
use crate::{Result, verify_pinned_jar};
use std::path::{Path, PathBuf};

const HASHES: &str = include_str!("../../docs/DEPENDENCY-CANDIDATES-SHA256.txt");
const GSON: &str = "com/google/code/gson/gson/2.15.0/gson-2.15.0.jar";
const JNA: &str = "net/java/dev/jna/jna/5.19.1/jna-5.19.1.jar";
const PLATFORM: &str = "net/java/dev/jna/jna-platform/5.19.1/jna-platform-5.19.1.jar";

#[derive(Clone, Copy, Default, PartialEq, Eq, Debug)]
pub struct Candidates { pub gson: bool, pub jna: bool, pub log4j: bool }
impl Candidates {
    pub fn enabled(self) -> bool { self.gson || self.jna || self.log4j }
    pub fn label(self) -> &'static str { match (self.gson, self.jna, self.log4j) {
        (false, false, false) => "original", (true, false, false) => "gson", (false, true, false) => "jna", (true, true, false) => "gson-jna",
        (false, false, true) => "log4j", (true, false, true) => "gson-log4j", (false, true, true) => "jna-log4j", (true, true, true) => "gson-jna-log4j",
    }}
    pub fn replaces(self, relative: &str) -> bool {
        (self.gson && relative == "com/google/code/gson/gson/2.2.4/gson-2.2.4.jar") ||
        (self.jna && matches!(relative,
            "net/java/dev/jna/jna/3.4.0/jna-3.4.0.jar" | "net/java/dev/jna/platform/3.4.0/platform-3.4.0.jar")) ||
        (self.log4j && matches!(relative,
            "org/apache/logging/log4j/log4j-api/2.0-beta9-fixed/log4j-api-2.0-beta9-fixed.jar" |
            "org/apache/logging/log4j/log4j-core/2.0-beta9-fixed/log4j-core-2.0-beta9-fixed.jar"))
    }
    pub fn paths(self, root: &Path) -> Result<Vec<PathBuf>> {
        let mut paths = Vec::new();
        for (enabled, relative) in [(self.gson, GSON), (self.jna, JNA), (self.jna, PLATFORM), (self.log4j, "org/apache/logging/log4j/log4j-api/2.26.1/log4j-api-2.26.1.jar"), (self.log4j, "org/apache/logging/log4j/log4j-core/2.26.1/log4j-core-2.26.1.jar")] {
            if enabled {
                let name = relative.rsplit('/').next().ok_or("Invalid candidate path")?;
                let path = crate::cache_root(root).join("tools/dependency-candidates").join(name);
                verify_pinned_jar(&path, relative, HASHES)?;
                paths.push(path);
            }
        }
        Ok(paths)
    }
    pub fn require_original_for_online(self) -> Result<()> {
        if self.enabled() { return Err("Experimental dependencies are local-only. Disable Gson/JNA/Log4j before Microsoft sign-in.".into()); }
        Ok(())
    }
    pub fn local_instance(self, smoke: bool) -> String {
        if self.enabled() {
            format!("{}-{}", if smoke { "build/dependency-launcher-smoke" } else { "instance-candidates" }, self.label())
        } else { "instance".into() }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn selection_is_independent_and_pinned() {
        let root = Path::new(env!("CARGO_MANIFEST_DIR")).parent().unwrap();
        for gson in [false, true] { for jna in [false, true] { for log4j in [false, true] {
            let selection = Candidates{gson, jna, log4j};
            let removed: Vec<_> = crate::LIBRARIES.lines().filter(|p| selection.replaces(p)).collect();
            let additions = selection.paths(root).unwrap();
            assert_eq!(removed.len(), usize::from(gson) + 2 * usize::from(jna) + 2 * usize::from(log4j));
            assert_eq!(removed.len(), additions.len());
            assert_eq!(selection.require_original_for_online().is_ok(), !selection.enabled());
            assert!(!selection.replaces("com/mojang/authlib/1.5.21/authlib-1.5.21.jar"));
            assert!(!selection.replaces("io/netty/netty-all/4.0.23.Final/netty-all-4.0.23.Final.jar"));
            if selection.enabled() { assert!(selection.local_instance(false).starts_with("instance-candidates-")); }
        }}}
    }
    #[test]
    fn prepared_classpath_has_exactly_one_version_per_library() {
        let root = Path::new(env!("CARGO_MANIFEST_DIR")).parent().unwrap().to_path_buf();
        for gson in [false, true] { for jna in [false, true] { for log4j in [false, true] {
            let options = crate::Options {root: root.clone(), source: crate::cache_root(&root).join("runtime"), memory: 4096,
                optimized: false, candidates: Candidates {gson, jna, log4j}};
            let prepared = crate::prepare(&options).unwrap();
            let names: Vec<_> = std::env::split_paths(&prepared.classpath).map(|p| p.file_name().unwrap().to_string_lossy().into_owned()).collect();
            let actual_lwjgl: Vec<_> = names.iter().filter(|n|n.starts_with("lwjgl-")).map(String::as_str).collect();
            let expected_lwjgl: Vec<_> = crate::LWJGL3_HASHES.lines().filter_map(|line|line.split_once(' ').map(|(name,_)|name)).collect();
            assert_eq!(actual_lwjgl,expected_lwjgl);
            assert!(!names.iter().any(|n|n.starts_with("lwjgl_util-")||n.contains("2.9.4-nightly")));
            assert!(prepared.natives.ends_with("natives-lwjgl3"));
            assert!(prepared.compat.ends_with("legacycore-lwjgl3-compat.jar"));
            for (name, expected) in [("gson-2.2.4.jar", !gson), ("gson-2.15.0.jar", gson),
                ("jna-3.4.0.jar", !jna), ("platform-3.4.0.jar", !jna),
                ("jna-5.19.1.jar", jna), ("jna-platform-5.19.1.jar", jna),
                ("log4j-api-2.0-beta9-fixed.jar", !log4j), ("log4j-core-2.0-beta9-fixed.jar", !log4j), ("log4j-api-2.26.1.jar", log4j), ("log4j-core-2.26.1.jar", log4j), ("authlib-1.5.21.jar", true), ("netty-all-4.0.23.Final.jar", true)] {
                assert_eq!(names.iter().filter(|n| n.as_str() == name).count(), usize::from(expected), "{name}: {options:?}", options = options.candidates);
            }
        }}}
    }
    #[test]
    fn rejects_wrong_artifact_and_missing_pin() {
        let root = Path::new(env!("CARGO_MANIFEST_DIR")).parent().unwrap();
        let path = crate::cache_root(root).join("tools/dependency-candidates/gson-2.15.0.jar");
        assert!(verify_pinned_jar(&path, JNA, HASHES).is_err());
        assert!(verify_pinned_jar(&path, GSON, "").is_err());
    }
}
