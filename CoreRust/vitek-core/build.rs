use std::env;
use std::fs;
use std::path::PathBuf;

fn main() {
    let manifest_dir = PathBuf::from(env::var("CARGO_MANIFEST_DIR").expect("CARGO_MANIFEST_DIR"));
    let version_path = manifest_dir.join("../../VERSION");
    println!("cargo:rerun-if-changed={}", version_path.display());

    let version = fs::read_to_string(&version_path)
        .expect("Failed to read ../../VERSION")
        .trim()
        .to_string();
    assert!(!version.is_empty(), "VERSION file must not be empty");

    let out_dir = PathBuf::from(env::var("OUT_DIR").expect("OUT_DIR"));
    let dest = out_dir.join("version.rs");
    let contents = format!(
        "pub const CORE_VERSION_STR: &str = \"{v}\";\npub const CORE_VERSION_CSTR: &[u8] = b\"{v}\\0\";\n",
        v = version
    );
    fs::write(dest, contents).expect("Failed to write version.rs");

    // Without a soname, libvitek_jni.so records this library by its path on the build machine, and
    // Android then cannot find it: the keyboard crashes as soon as it opens.
    if env::var("CARGO_CFG_TARGET_OS").as_deref() == Ok("android") {
        println!("cargo:rustc-cdylib-link-arg=-Wl,-soname,libvitek_core.so");
    }
}
