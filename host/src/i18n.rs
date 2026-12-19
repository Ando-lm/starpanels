//! Runtime language selection for the Host.
//!
//! English is the source/default language. Italian is selected when the operating system reports an
//! Italian locale (`sys_locale`, e.g. LANG/LC_ALL on Linux, GetUserDefaultLocaleName on Windows).
//! Unit tests always run with English strings so assertions stay deterministic.

#[cfg(test)]
pub fn italian() -> bool {
    false
}

#[cfg(not(test))]
pub fn italian() -> bool {
    use std::sync::OnceLock;
    static IT: OnceLock<bool> = OnceLock::new();
    *IT.get_or_init(|| {
        sys_locale::get_locale()
            .map(|l| l.to_ascii_lowercase().starts_with("it"))
            .unwrap_or(false)
    })
}

/// Picks the English or Italian text according to the Host operating-system language.
pub fn t<'a>(en: &'a str, it: &'a str) -> &'a str {
    if italian() {
        it
    } else {
        en
    }
}

/// Like [t], for formatted messages. Both templates use the same `{}` placeholder order.
#[macro_export]
macro_rules! lfmt {
    ($en:literal, $it:literal $(, $arg:expr)* $(,)?) => {
        if $crate::i18n::italian() {
            format!($it $(, $arg)*)
        } else {
            format!($en $(, $arg)*)
        }
    };
}
