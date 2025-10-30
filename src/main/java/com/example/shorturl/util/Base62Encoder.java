package com.example.shorturl.util;

/**
 * Base62编码工具类
 * 用于将数据库自增ID转换为短链接标识符
 * 
 * Base62字符集: 0-9a-zA-Z (共62个字符)
 * 编码示例:
 * - ID=1 -> "000001"
 * - ID=62 -> "000010"
 * - ID=1000000 -> "004c92"
 */
public class Base62Encoder {
    
    /**
     * Base62字符集
     * 包含数字0-9、小写字母a-z、大写字母A-Z
     */
    private static final String BASE62_CHARS = 
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    
    /**
     * 进制基数
     */
    private static final int BASE = 62;
    
    /**
     * 短码最小长度
     * 6位可表示 62^6 = 56,800,235,584 (约568亿)种组合
     */
    private static final int MIN_LENGTH = 6;
    
    /**
     * 将长整型数字编码为Base62字符串
     * 
     * @param num 要编码的数字(通常是数据库自增ID)
     * @return Base62编码的字符串,最少6位
     */
    public static String encode(long num) {
        // 特殊情况: 数字为0
        if (num == 0) {
            return "0".repeat(MIN_LENGTH);
        }
        
        StringBuilder encoded = new StringBuilder();
        
        // 使用除法和取余将数字转换为Base62
        while (num > 0) {
            int remainder = (int) (num % BASE);
            encoded.append(BASE62_CHARS.charAt(remainder));
            num = num / BASE;
        }
        
        // 补齐到最小长度
        while (encoded.length() < MIN_LENGTH) {
            encoded.append('0');
        }
        
        // 反转字符串得到正确的顺序
        return encoded.reverse().toString();
    }
    
    /**
     * 将Base62字符串解码为长整型数字
     * 此方法为预留功能,当前项目中暂未使用
     * 
     * @param str Base62编码的字符串
     * @return 解码后的数字
     */
    public static long decode(String str) {
        long decoded = 0;
        for (char c : str.toCharArray()) {
            decoded = decoded * BASE + BASE62_CHARS.indexOf(c);
        }
        return decoded;
    }
}