use std::panic::{AssertUnwindSafe, catch_unwind};
use std::ptr;
use std::slice;
use std::sync::atomic::AtomicBool;

use codecs::color::Target;
use codecs::image::Samples;
use jni::JNIEnv;
use jni::objects::{JByteBuffer, JClass, JValue};
use jni::sys::{jint, jobject};

// Matches the bound used for remote images by Immich's Android viewer.
const MAX_PIXEL_SIZE: usize = 16384;

#[unsafe(no_mangle)]
pub extern "system" fn Java_nl_giejay_android_tv_immich_shared_jxl_JxlNative_decode(
    mut env: JNIEnv,
    class: JClass,
    buffer: JByteBuffer,
    width: jint,
    height: jint,
) -> jobject {
    // A malformed file must not unwind across JNI. A pending Java exception propagates normally.
    catch_unwind(AssertUnwindSafe(|| {
        decode_bitmap(&mut env, class, buffer, width, height)
    }))
    .ok()
    .flatten()
    .unwrap_or(ptr::null_mut())
}

fn decode_bitmap(
    env: &mut JNIEnv,
    class: JClass,
    buffer: JByteBuffer,
    width: jint,
    height: jint,
) -> Option<jobject> {
    let length = env.get_direct_buffer_capacity(&buffer).ok()?;
    let address = env.get_direct_buffer_address(&buffer).ok()?;
    // SAFETY: Kotlin passes a direct slice covering just the encoded bytes and keeps it
    // alive and unmodified for the duration of this synchronous call.
    let encoded = unsafe { slice::from_raw_parts(address, length) };
    let options = codecs::Options {
        color_space: Target::Srgb,
        target_size: (width > 0 && height > 0).then_some((width as usize, height as usize)),
        max_pixel_size: MAX_PIXEL_SIZE,
    };
    let image = codecs::decode(encoded, &options, &AtomicBool::new(false))?;
    let Samples::U8(rgba) = image.samples else {
        return None;
    };
    let pixels = rgba.pixels();
    // SAFETY: copyToBitmap copies these bytes synchronously and never retains the buffer.
    // rgba owns the allocation until the Java call returns, including on exception.
    let bytes = unsafe {
        env.new_direct_byte_buffer(pixels.as_ptr().cast_mut().cast(), size_of_val(pixels))
    }
    .ok()?;
    env.call_static_method(
        class,
        "copyToBitmap",
        "(IILjava/nio/ByteBuffer;)Landroid/graphics/Bitmap;",
        &[
            JValue::Int(rgba.width() as jint),
            JValue::Int(rgba.height() as jint),
            JValue::Object(&bytes),
        ],
    )
    .ok()?
    .l()
    .ok()
    .map(|bitmap| bitmap.into_raw())
}
