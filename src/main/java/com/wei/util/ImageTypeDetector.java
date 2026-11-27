package com.wei.util;

/**
 * 图片魔数嗅探（防伪造 MIME）。
 *
 * <p>规范依据（docs/接口规范.md 3.5.2）：前端声明的 Content-Type 不可信，
 * 后端必须读文件头判断真实类型；白名单为 jpeg/png/webp/gif。
 *
 * <p>魔数表（与规范 3.5.2 一致）：
 * <ul>
 *   <li>JPEG：{@code FF D8 FF}</li>
 *   <li>PNG：{@code 89 50 4E 47}</li>
 *   <li>GIF：{@code 47 49 46 38}（"GIF8"）</li>
 *   <li>WEBP：偏移 0 处 "RIFF"，偏移 8 处 "WEBP"</li>
 * </ul>
 */
public final class ImageTypeDetector {

    /** 嗅探所需的最小字节数（WEBP 需要读到偏移 8~11，故取 12）。 */
    public static final int HEADER_LENGTH = 12;

    private ImageTypeDetector() {
    }

    /** 受支持的图片类型：MIME 与落库/落 OSS 时使用的扩展名绑定，避免两处不一致。 */
    public enum ImageType {

        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        GIF("image/gif", "gif"),
        WEBP("image/webp", "webp");

        private final String mimeType;
        private final String extension;

        ImageType(String mimeType, String extension) {
            this.mimeType = mimeType;
            this.extension = extension;
        }

        public String mimeType() {
            return mimeType;
        }

        public String extension() {
            return extension;
        }
    }

    /**
     * 根据文件头字节判断真实图片类型。
     *
     * @param header 文件前 {@link #HEADER_LENGTH} 个字节（允许短于该长度）
     * @return 识别出的类型；无法识别或字节不足时返回 {@code null}
     */
    public static ImageType detect(byte[] header) {
        if (header == null) {
            return null;
        }
        // JPEG：FF D8 FF
        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return ImageType.JPEG;
        }
        // PNG：89 50 4E 47（'\\x89' 'P' 'N' 'G'）
        if (header.length >= 4
                && (header[0] & 0xFF) == 0x89
                && (header[1] & 0xFF) == 'P'
                && (header[2] & 0xFF) == 'N'
                && (header[3] & 0xFF) == 'G') {
            return ImageType.PNG;
        }
        // GIF：47 49 46 38（"GIF8"）
        if (header.length >= 4
                && (header[0] & 0xFF) == 'G'
                && (header[1] & 0xFF) == 'I'
                && (header[2] & 0xFF) == 'F'
                && (header[3] & 0xFF) == '8') {
            return ImageType.GIF;
        }
        // WEBP：偏移 0 处 "RIFF"，偏移 8 处 "WEBP"
        if (header.length >= 12
                && (header[0] & 0xFF) == 'R'
                && (header[1] & 0xFF) == 'I'
                && (header[2] & 0xFF) == 'F'
                && (header[3] & 0xFF) == 'F'
                && (header[8] & 0xFF) == 'W'
                && (header[9] & 0xFF) == 'E'
                && (header[10] & 0xFF) == 'B'
                && (header[11] & 0xFF) == 'P') {
            return ImageType.WEBP;
        }
        return null;
    }
}