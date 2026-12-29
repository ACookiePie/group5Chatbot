package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import java.net.*;
import java.util.List;
import okhttp3.OkHttpClient;

public final class PublicEndpoint {
    private PublicEndpoint() {}

    public static List<InetAddress> resolve(String host) throws UnknownHostException {
        List<InetAddress> addresses = List.of(InetAddress.getAllByName(host));
        for (var ip : addresses) {
            byte[] bytes = ip.getAddress();
            int a = bytes[0]&255, b = bytes[1]&255, c = bytes[2]&255;
            boolean reserved = bytes.length == 4
                ? a==0 || a>=224 || (a==100 && b>=64 && b<=127)
                    || (a==198 && (b==18 || b==19 || b==51 && c==100))
                    || (a==192 && ((b==0 && (c==0 || c==2)) || (b==31 && c==196)
                        || (b==52 && c==193) || (b==88 && c==99) || (b==175 && c==48)))
                    || (a==203 && b==0 && c==113)
                : (a & 224)!=32 || a==32 && (b==2 || b==1 && (c<2 || c==13 && (bytes[3]&255)==184))
                    || a==63 && (b&240)==240;
            if (reserved || ip.isLoopbackAddress() || ip.isSiteLocalAddress()
                    || ip.isLinkLocalAddress() || ip.isMulticastAddress() || ip.isAnyLocalAddress())
                throw new UnknownHostException("仅支持公网服务");
        }
        return addresses;
    }

    // Supply the checked addresses directly to OkHttp, without a second resolver.
    public static OkHttpClient client(java.time.Duration timeout) {
        return new OkHttpClient.Builder().proxy(Proxy.NO_PROXY).dns(PublicEndpoint::resolve)
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(timeout).readTimeout(timeout).writeTimeout(timeout).build();
    }
}
