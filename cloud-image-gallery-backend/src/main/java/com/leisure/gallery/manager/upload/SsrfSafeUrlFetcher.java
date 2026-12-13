package com.leisure.gallery.manager.upload;

import cn.hutool.core.util.StrUtil;
import com.leisure.gallery.exception.BusinessException;
import com.leisure.gallery.exception.ErrorCode;
import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.conn.DnsResolver;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * SSRF 安全的 URL 下载器
 * <p>
 * 关键点：
 * 1. 初始 URL 与每一跳重定向都重新解析、校验真实 IP；
 * 2. 校验通过后通过自定义 DnsResolver 固定到该 IP，避免 DNS Rebinding；
 * 3. 禁止 HttpClient 自动跟随重定向，由本类手动逐跳处理；
 * 4. 限制协议、端口、重定向次数、超时、Content-Type 与文件大小。
 */
public final class SsrfSafeUrlFetcher {

    private static final int MAX_REDIRECTS = 5;

    private static final int CONNECT_TIMEOUT_MS = 5_000;

    private static final int SOCKET_TIMEOUT_MS = 8_000;

    /**
     * 响应体大小上限：10MB，超过直接中断下载
     */
    private static final long MAX_RESPONSE_BYTES = 10L * 1024 * 1024;

    /**
     * 协议白名单：仅允许 http / https（匹配前统一转小写，file、gopher、ftp、dict、jar 等一律拦截）
     */
    private static final Set<String> ALLOWED_SCHEMES = new HashSet<>(Arrays.asList("http", "https"));

    /**
     * 端口白名单：仅允许 80 和 443
     */
    private static final Set<Integer> ALLOWED_PORTS = new HashSet<>(Arrays.asList(80, 443));

    private static final List<String> ALLOWED_CONTENT_TYPES = Arrays.asList(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    private SsrfSafeUrlFetcher() {
    }

    /**
     * 校验 URL 语法与基础约束（不发起 DNS 查询）
     *
     * @param url 文件地址
     * @return 规范化后的 URI
     */
    public static URI validateUrl(String url) {
        if (StrUtil.isBlank(url)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址为空");
        }
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址格式不正确");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "仅支持 HTTP 或 HTTPS 协议的文件地址");
        }
        if (StrUtil.isBlank(uri.getHost())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址缺少主机名");
        }
        // 禁止 userInfo，避免 http://trusted.com@127.0.0.1 这类混淆
        if (uri.getUserInfo() != null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址格式不正确");
        }
        // 只允许 80/443 端口，未显式指定时按协议取默认端口，避免探测内网服务端口
        int port = uri.getPort() == -1
                ? ("https".equalsIgnoreCase(scheme) ? 443 : 80)
                : uri.getPort();
        if (!ALLOWED_PORTS.contains(port)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址端口不合法，仅支持 80 或 443");
        }
        return uri;
    }

    /**
     * 下载文件到本地临时文件
     *
     * @param url      文件地址
     * @param target   目标临时文件
     * @param maxBytes 最大允许字节数
     */
    public static void download(String url, File target, long maxBytes) {
        URI current = validateUrl(url);
        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            // 每一跳都重新解析并校验真实 IP，然后固定该 IP 发起请求
            InetAddress address = resolveAndValidate(current);
            try (CloseableHttpClient client = buildClient(address);
                 CloseableHttpResponse response = client.execute(buildGet(current))) {
                int status = response.getStatusLine().getStatusCode();
                if (isRedirect(status)) {
                    if (redirectCount == MAX_REDIRECTS) {
                        throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址重定向次数过多");
                    }
                    String location = getHeader(response, "Location");
                    if (StrUtil.isBlank(location)) {
                        throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址重定向缺少目标地址");
                    }
                    URI next = current.resolve(location.trim());
                    // 下一跳重新走完整校验
                    current = validateUrl(next.toString());
                    continue;
                }
                if (status != 200) {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "图片地址无法访问");
                }
                validateContentType(response);
                validateAndWrite(response.getEntity(), target, maxBytes);
                return;
            } catch (BusinessException e) {
                throw e;
            } catch (IOException e) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "图片下载失败");
            }
        }
        throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址重定向次数过多");
    }

    /**
     * 解析主机并校验所有解析结果，返回固定使用的公网 IP
     */
    private static InetAddress resolveAndValidate(URI uri) {
        String host = uri.getHost();
        if (StrUtil.isBlank(host)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件地址缺少主机名");
        }
        // IPv6 字面量可能带方括号
        String lookupHost = host.startsWith("[") && host.endsWith("]")
                ? host.substring(1, host.length() - 1)
                : host;
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(lookupHost);
        } catch (UnknownHostException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "无法解析文件地址的主机");
        }
        if (addresses == null || addresses.length == 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "无法解析文件地址的主机");
        }
        for (InetAddress address : addresses) {
            if (!isPublicAddress(address)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "不允许访问内网或保留地址");
            }
        }
        return addresses[0];
    }

    /**
     * 构造固定 DNS 解析结果的 HttpClient，防止校验后 DNS 被重新解析
     */
    private static CloseableHttpClient buildClient(InetAddress address) {
        DnsResolver dnsResolver = host -> new InetAddress[]{address};
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(CONNECT_TIMEOUT_MS)
                .setConnectionRequestTimeout(CONNECT_TIMEOUT_MS)
                .setSocketTimeout(SOCKET_TIMEOUT_MS)
                .setRedirectsEnabled(false)
                .build();
        return HttpClients.custom()
                .setDnsResolver(dnsResolver)
                .setDefaultRequestConfig(requestConfig)
                .disableRedirectHandling()
                .disableAutomaticRetries()
                .disableCookieManagement()
                .build();
    }

    private static HttpGet buildGet(URI uri) {
        HttpGet get = new HttpGet(uri);
        get.setHeader("User-Agent", USER_AGENT);
        get.setHeader("Accept", "image/*");
        get.setHeader("Accept-Encoding", "identity");
        return get;
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private static String getHeader(CloseableHttpResponse response, String name) {
        Header header = response.getFirstHeader(name);
        return header == null ? null : header.getValue();
    }

    private static void validateContentType(CloseableHttpResponse response) {
        String contentType = getHeader(response, "Content-Type");
        if (StrUtil.isBlank(contentType)) {
            return;
        }
        String mimeType = contentType.split(";")[0].trim().toLowerCase();
        if (!ALLOWED_CONTENT_TYPES.contains(mimeType)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件类型错误");
        }
    }

    /**
     * 流式写入并限制大小，避免超大响应占用磁盘/内存
     */
    private static void validateAndWrite(HttpEntity entity, File target, long maxBytes) throws IOException {
        if (entity == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件内容为空");
        }
        // 业务上限与响应体硬上限（10MB）取较小值
        long limit = Math.min(maxBytes, MAX_RESPONSE_BYTES);
        long contentLength = entity.getContentLength();
        if (contentLength > 0 && contentLength > limit) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件大小超过限制");
        }
        long total = 0;
        try (InputStream inputStream = entity.getContent();
             OutputStream outputStream = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                total += read;
                if (total > limit) {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件大小超过限制");
                }
                outputStream.write(buffer, 0, read);
            }
        }
        if (total == 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件内容为空");
        }
    }

    /**
     * 判断是否公网地址，拦截内网、回环、链路本地、保留、组播等网段
     */
    static boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return false;
        }
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            return isPublicIpv4(bytes);
        }
        return isPublicIpv6(bytes);
    }

    private static boolean isPublicIpv4(byte[] bytes) {
        int b0 = bytes[0] & 0xFF;
        int b1 = bytes[1] & 0xFF;
        int b2 = bytes[2] & 0xFF;
        // 0.0.0.0/8、10/8、127/8
        if (b0 == 0 || b0 == 10 || b0 == 127) {
            return false;
        }
        // 100.64.0.0/10 运营商级 NAT（含云厂商内网地址）
        if (b0 == 100 && (b1 & 0xC0) == 64) {
            return false;
        }
        // 169.254.0.0/16 链路本地（含 169.254.169.254 元数据地址）
        if (b0 == 169 && b1 == 254) {
            return false;
        }
        // 172.16.0.0/12
        if (b0 == 172 && (b1 & 0xF0) == 16) {
            return false;
        }
        // 192.0.0.0/24、192.0.2.0/24、192.88.99.0/24、192.168.0.0/16
        if (b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2)) {
            return false;
        }
        if (b0 == 192 && b1 == 88 && b2 == 99) {
            return false;
        }
        if (b0 == 192 && b1 == 168) {
            return false;
        }
        // 198.18.0.0/15、198.51.100.0/24
        if (b0 == 198 && ((b1 & 0xFE) == 18 || (b1 == 51 && b2 == 100))) {
            return false;
        }
        // 203.0.113.0/24
        if (b0 == 203 && b1 == 0 && b2 == 113) {
            return false;
        }
        // 224.0.0.0/4 组播、240.0.0.0/4 保留（含广播地址）
        return (b0 & 0xF0) != 224 && (b0 & 0xF0) != 240;
    }

    private static boolean isPublicIpv6(byte[] bytes) {
        // IPv4-mapped IPv6: ::ffff:a.b.c.d
        boolean mapped = true;
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                mapped = false;
                break;
            }
        }
        if (mapped && (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF) {
            return isPublicIpv4(new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]});
        }
        // ::、::1 以及 IPv4-compatible 地址
        boolean compatible = true;
        for (int i = 0; i < 12; i++) {
            if (bytes[i] != 0) {
                compatible = false;
                break;
            }
        }
        if (compatible) {
            return false;
        }
        int b0 = bytes[0] & 0xFF;
        int b1 = bytes[1] & 0xFF;
        int b2 = bytes[2] & 0xFF;
        int b3 = bytes[3] & 0xFF;
        // fc00::/7 唯一本地地址
        if ((b0 & 0xFE) == 0xFC) {
            return false;
        }
        // fe80::/10 链路本地、fec0::/10 站点本地
        if (b0 == 0xFE && ((b1 & 0xC0) == 0x80 || (b1 & 0xC0) == 0xC0)) {
            return false;
        }
        // ff00::/8 组播
        if (b0 == 0xFF) {
            return false;
        }
        // 2001:db8::/32 文档地址、2001::/32 Teredo、2002::/16 6to4
        if (b0 == 0x20 && b1 == 0x01 && ((b2 == 0x0D && b3 == 0xB8) || (b2 == 0 && b3 == 0))) {
            return false;
        }
        if (b0 == 0x20 && b1 == 0x02) {
            return false;
        }
        // 64:ff9b::/96 NAT64，校验内嵌 IPv4
        if (b0 == 0 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B) {
            return isPublicIpv4(new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]});
        }
        return true;
    }
}
