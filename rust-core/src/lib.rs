//! Deterministic core math for MyStock.
//! Mirrors `app/src/main/java/com/mystock/app/core/CoreMathEngine.kt` exactly.
//! The Kotlin side uses `CoreBridge`, which automatically falls back to
//! `CoreMathEngine` when this native library is unavailable on a CI runner.

pub const TRANSFER_OK: i32 = 0;
pub const TRANSFER_INSUFFICIENT: i32 = 1;
pub const TRANSFER_INVALID_ARGS: i32 = 2;

pub fn total_units(multiplier: i32, sealed_bundles: i32, loose_units: i32) -> i32 {
    if multiplier < 1 || sealed_bundles < 0 || loose_units < 0 {
        return 0;
    }
    let total = (sealed_bundles as i64) * (multiplier as i64) + (loose_units as i64);
    total.min(i32::MAX as i64) as i32
}

pub fn decompose_total(total_units: i32, multiplier: i32) -> (i32, i32) {
    if total_units <= 0 || multiplier < 1 {
        return (0, 0);
    }
    (total_units / multiplier, total_units % multiplier)
}

pub fn normalize_sku(raw: &str) -> String {
    raw.trim().split_whitespace().collect::<Vec<_>>().join(" ").to_uppercase()
}

pub fn is_valid_barcode_checksum(code: &str) -> bool {
    let trimmed = code.trim();
    if trimmed.is_empty() || trimmed.len() > 64 {
        return false;
    }
    if !trimmed.chars().all(|c| c.is_ascii_digit()) {
        return trimmed.len() >= 2 && trimmed.chars().all(|c| !c.is_control());
    }
    match trimmed.len() {
        8 | 12 | 13 => {
            let digits: Vec<u32> = trimmed.chars().map(|c| c.to_digit(10).unwrap()).collect();
            let check = *digits.last().unwrap();
            let sum: u32 = digits[..digits.len() - 1]
                .iter()
                .rev()
                .enumerate()
                .map(|(i, d)| if i % 2 == 0 { d * 3 } else { *d })
                .sum();
            (10 - (sum % 10)) % 10 == check
        }
        _ => true,
    }
}

pub fn validate_transfer(
    available_bundles: i32,
    available_loose: i32,
    multiplier: i32,
    delta_bundles: i32,
    delta_units: i32,
    allow_negative: bool,
) -> i32 {
    if multiplier < 1 || available_bundles < 0 || available_loose < 0 {
        return TRANSFER_INVALID_ARGS;
    }
    if delta_bundles == 0 && delta_units == 0 {
        return TRANSFER_INVALID_ARGS;
    }
    let requested = total_units(multiplier, delta_bundles.abs(), delta_units.abs());
    let available = total_units(multiplier, available_bundles, available_loose);
    if !allow_negative && requested > available {
        return TRANSFER_INSUFFICIENT;
    }
    TRANSFER_OK
}

#[cfg(target_os = "android")]
mod jni_bridge {
    use super::*;
    use jni::objects::{JClass, JString};
    use jni::sys::{jboolean, jint, jintArray, jstring, JNI_FALSE, JNI_TRUE};
    use jni::JNIEnv;

    #[no_mangle]
    pub extern "system" fn Java_com_mystock_app_core_NativeCore_nativeTotalUnits(
        _env: JNIEnv,
        _class: JClass,
        multiplier: jint,
        sealed_bundles: jint,
        loose_units: jint,
    ) -> jint {
        total_units(multiplier, sealed_bundles, loose_units)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystock_app_core_NativeCore_nativeDecomposeTotal(
        env: JNIEnv,
        _class: JClass,
        total: jint,
        multiplier: jint,
    ) -> jintArray {
        let (bundles, loose) = decompose_total(total, multiplier);
        let array = env.new_int_array(2).expect("int array allocation");
        let values = [bundles, loose];
        env.set_int_array_region(&array, 0, &values).expect("int array fill");
        array.into_raw()
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystock_app_core_NativeCore_nativeNormalizeSku(
        mut env: JNIEnv,
        _class: JClass,
        raw: JString,
    ) -> jstring {
        let input: String = env.get_string(&raw).map(|s| s.into()).unwrap_or_default();
        env.new_string(normalize_sku(&input))
            .expect("string allocation")
            .into_raw()
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystock_app_core_NativeCore_nativeChecksumValid(
        mut env: JNIEnv,
        _class: JClass,
        code: JString,
    ) -> jboolean {
        let input: String = env.get_string(&code).map(|s| s.into()).unwrap_or_default();
        if is_valid_barcode_checksum(&input) { JNI_TRUE } else { JNI_FALSE }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystock_app_core_NativeCore_nativeValidateTransfer(
        _env: JNIEnv,
        _class: JClass,
        available_bundles: jint,
        available_loose: jint,
        multiplier: jint,
        delta_bundles: jint,
        delta_units: jint,
        allow_negative: jboolean,
    ) -> jint {
        validate_transfer(
            available_bundles,
            available_loose,
            multiplier,
            delta_bundles,
            delta_units,
            allow_negative == JNI_TRUE,
        )
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_bundles_and_loose() {
        assert_eq!(total_units(12, 3, 5), 41);
        assert_eq!(decompose_total(41, 12), (3, 5));
        assert_eq!(total_units(50, 1, 0), 50);
        assert_eq!(total_units(0, 2, 3), 0);
    }

    #[test]
    fn normalizes_sku_deterministically() {
        assert_eq!(normalize_sku("  ncert  maths  class-10 "), "NCERT MATHS CLASS-10");
    }

    #[test]
    fn validates_ean13_checksum() {
        assert!(is_valid_barcode_checksum("9788176252270"));
        assert!(!is_valid_barcode_checksum("9788176252275"));
        assert!(is_valid_barcode_checksum("MYSTOCK-QR-42"));
    }

    #[test]
    fn validates_transfer_stock() {
        assert_eq!(validate_transfer(3, 5, 12, 2, 0, false), TRANSFER_OK);
        assert_eq!(validate_transfer(1, 0, 12, 2, 0, false), TRANSFER_INSUFFICIENT);
        assert_eq!(validate_transfer(1, 0, 12, 2, 0, true), TRANSFER_OK);
        assert_eq!(validate_transfer(1, 0, 12, 0, 0, false), TRANSFER_INVALID_ARGS);
    }
}
