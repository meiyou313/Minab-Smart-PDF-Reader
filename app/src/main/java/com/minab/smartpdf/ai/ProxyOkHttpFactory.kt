package com.minab.smartpdf.ai

import com.minab.smartpdf.domain.model.ProxyConfig
import com.minab.smartpdf.domain.model.ProxyType
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.concurrent.TimeUnit

class ProxyOkHttpFactory {

    fun create(proxyConfig: ProxyConfig): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        val host = proxyConfig.host.trim()
        if (proxyConfig.type != ProxyType.DIRECT && host.isNotEmpty() && proxyConfig.port in 1..65535) {
            val javaProxyType = when (proxyConfig.type) {
                ProxyType.HTTP -> Proxy.Type.HTTP
                ProxyType.SOCKS5 -> Proxy.Type.SOCKS
                ProxyType.DIRECT -> Proxy.Type.DIRECT
            }
            builder.proxy(Proxy(javaProxyType, InetSocketAddress(host, proxyConfig.port)))

            val user = proxyConfig.username.trim()
            val pass = proxyConfig.password
            if (user.isNotEmpty()) {
                if (proxyConfig.type == ProxyType.HTTP) {
                    builder.proxyAuthenticator(Authenticator { _, response ->
                        if (response.request.header("Proxy-Authorization") != null) {
                            return@Authenticator null
                        }
                        val credential = Credentials.basic(user, pass)
                        response.request.newBuilder()
                            .header("Proxy-Authorization", credential)
                            .build()
                    })
                } else {
                    java.net.Authenticator.setDefault(object : java.net.Authenticator() {
                        override fun getPasswordAuthentication(): PasswordAuthentication {
                            return PasswordAuthentication(user, pass.toCharArray())
                        }
                    })
                }
            }
        }
        return builder.build()
    }
}
