/*
 * Licensed to the Nervousync Studio (NSYC) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.nervousync.mail.config;

import jakarta.xml.bind.Unmarshaller;
import jakarta.xml.bind.annotation.*;
import org.nervousync.annotations.beans.OutputConfig;
import org.nervousync.annotations.beans.Signature;
import org.nervousync.annotations.configs.Password;
import org.nervousync.commons.Globals;
import org.nervousync.enumerations.mail.MailProtocol;
import org.nervousync.enumerations.mail.SecureProtocol;
import org.nervousync.proxy.ProxyConfig;

import java.io.Serial;
import java.io.Serializable;

/**
 * <h2 class="en-US">Mail configure information define</h2>
 * <h2 class="zh-CN">邮件配置信息定义</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Jul 31, 2021 19:06:18 $
 */
@OutputConfig
@Signature("signature")
@XmlType(name = "mail_config", namespace = "https://nervousync.org/schemas/mail")
@XmlRootElement(name = "mail_config", namespace = "https://nervousync.org/schemas/mail")
@XmlAccessorType(XmlAccessType.NONE)
public final class MailConfig implements Serializable {
	/**
	 * <span class="en-US">Serial version UID</span>
	 * <span class="zh-CN">序列化UID</span>
	 */
	@Serial
	private static final long serialVersionUID = -506685998495058905L;
	/**
	 * <span class="en-US">Mail account username</span>
	 * <span class="zh-CN">邮件账户用户名</span>
	 */
	@XmlElement(name = "username")
	private String userName;
	/**
	 * <span class="en-US">Mail account password</span>
	 * <span class="zh-CN">邮件账户密码</span>
	 */
	@Password
	@XmlElement(name = "password")
	private String password;
	/**
	 * <span class="en-US">Proxy configure information</span>
	 * <span class="zh-CN">代理服务器配置信息</span>
	 */
	@XmlElement(name = "proxy_config", type = ProxyConfig.class)
	private ProxyConfig proxyConfig = ProxyConfig.redirect();
	/**
	 * <span class="en-US">Mail send server config</span>
	 * <span class="zh-CN">邮件发送服务器配置信息</span>
	 */
	@XmlElement(name = "send_config")
	private ServerConfig sendConfig;
	/**
	 * <span class="en-US">Mail receive server config</span>
	 * <span class="zh-CN">邮件接收服务器配置信息</span>
	 */
	@XmlElement(name = "receive_config")
	private ServerConfig receiveConfig;
	/**
	 * <span class="en-US">Attaches the file storage path</span>
	 * <span class="zh-CN">附件文件的保存地址</span>
	 */
	@XmlElement(name = "storage_path")
	private String storagePath;
	/**
	 * <span class="en-US">Key store path</span>
	 * <span class="zh-CN">密钥库地址</span>
	 */
	@XmlElement(name = "key_store_path")
	private String storePath;
	/**
	 * <span class="en-US">Key store password</span>
	 * <span class="zh-CN">密钥库密码</span>
	 */
	@Password
	@XmlElement(name = "key_store_password")
	private String storePassword;
	/**
	 * <span class="en-US">Item alias name</span>
	 * <span class="zh-CN">条目别名</span>
	 */
	@XmlElement(name = "alias_name")
	private String aliasName;
	/**
	 * <span class="en-US">Private key password</span>
	 * <span class="zh-CN">私钥密码</span>
	 */
	@Password
	@XmlElement(name = "key_password")
	private String keyPassword;
	/**
	 * <span class="en-US">Last modified timestamp</span>
	 * <span class="zh-CN">最后修改时间戳</span>
	 */
	@XmlElement(name = "last_modified")
	private long lastModified = Globals.DEFAULT_VALUE_LONG;
	/**
	 * <span class="en-US">Digital Signature</span>
	 * <span class="zh-CN">数字签名</span>
	 */
	@XmlElement
	private String signature;

	/**
	 * <h3 class="en-US">Constructor method for MailConfig</h3>
	 * <h3 class="zh-CN">MailConfig构造方法</h3>
	 */
	public MailConfig() {
	}

	// The enclosing XML element determines the server role.
	// 根据所在的 XML 元素恢复服务器的收发角色。
	private void afterUnmarshal(final Unmarshaller unmarshaller, final Object parent) {
		if (this.sendConfig != null) {
			this.sendConfig.sendConfig = true;
		}
		if (this.receiveConfig != null) {
			this.receiveConfig.sendConfig = false;
		}
	}

	/**
	 * <h3 class="en-US">Getter method for mail account username</h3>
	 * <h3 class="zh-CN">邮件账户用户名的Getter方法</h3>
	 *
	 * @return <span class="en-US">Mail account username</span>
	 * <span class="zh-CN">邮件账户用户名</span>
	 */
	public String getUserName() {
		return this.userName;
	}

	/**
	 * <h3 class="en-US">Setter method for mail account username</h3>
	 * <h3 class="zh-CN">邮件账户用户名的Setter方法</h3>
	 *
	 * @param userName <span class="en-US">Mail account username</span>
	 *                 <span class="zh-CN">邮件账户用户名</span>
	 */
	public void setUserName(final String userName) {
		this.userName = userName;
	}

	/**
	 * <h3 class="en-US">Getter method for mail account password</h3>
	 * <h3 class="zh-CN">邮件账户密码的Getter方法</h3>
	 *
	 * @return <span class="en-US">Mail account password</span>
	 * <span class="zh-CN">邮件账户密码</span>
	 */
	public String getPassword() {
		return this.password;
	}

	/**
	 * <h3 class="en-US">Setter method for mail account password</h3>
	 * <h3 class="zh-CN">邮件账户密码的Setter方法</h3>
	 *
	 * @param password <span class="en-US">Mail account password</span>
	 *                 <span class="zh-CN">邮件账户密码</span>
	 */
	public void setPassword(final String password) {
		this.password = password;
	}

	/**
	 * <h3 class="en-US">Getter method for proxy configure information</h3>
	 * <h3 class="zh-CN">代理服务器配置信息的Getter方法</h3>
	 *
	 * @return <span class="en-US">Proxy configure information</span>
	 * <span class="zh-CN">代理服务器配置信息</span>
	 */
	public ProxyConfig getProxyConfig() {
		return this.proxyConfig;
	}

	/**
	 * <h3 class="en-US">Setter method for proxy configure information</h3>
	 * <h3 class="zh-CN">代理服务器配置信息的Setter方法</h3>
	 *
	 * @param proxyConfig <span class="en-US">Proxy configure information</span>
	 *                    <span class="zh-CN">代理服务器配置信息</span>
	 */
	public void setProxyConfig(final ProxyConfig proxyConfig) {
		this.proxyConfig = proxyConfig;
	}

	/**
	 * <h3 class="en-US">Getter method for mail sends server config</h3>
	 * <h3 class="zh-CN">邮件发送服务器配置信息的Getter方法</h3>
	 *
	 * <span class="en-US">Mail send server config</span>
	 * <span class="zh-CN">邮件发送服务器配置信息</span>
	 */
	public ServerConfig getSendConfig() {
		return this.sendConfig;
	}

	/**
	 * <h3 class="en-US">Setter method for mail send server config</h3>
	 * <h3 class="zh-CN">邮件发送服务器配置信息的Setter方法</h3>
	 *
	 * @param sendConfig <span class="en-US">Mail send server config</span>
	 *                   <span class="zh-CN">邮件发送服务器配置信息</span>
	 */
	public void setSendConfig(final ServerConfig sendConfig) {
		this.sendConfig = sendConfig;
	}

	/**
	 * <h3 class="en-US">Getter method for mail receives server config</h3>
	 * <h3 class="zh-CN">邮件接收服务器配置信息的Getter方法</h3>
	 *
	 * @return <span class="en-US">Mail receive server config</span>
	 * <span class="zh-CN">邮件接收服务器配置信息</span>
	 */
	public ServerConfig getReceiveConfig() {
		return this.receiveConfig;
	}

	/**
	 * <h3 class="en-US">Setter method for mail receives server config</h3>
	 * <h3 class="zh-CN">邮件接收服务器配置信息的Setter方法</h3>
	 *
	 * @param receiveConfig <span class="en-US">Mail receive server config</span>
	 *                      <span class="zh-CN">邮件接收服务器配置信息</span>
	 */
	public void setReceiveConfig(final ServerConfig receiveConfig) {
		this.receiveConfig = receiveConfig;
	}

	/**
	 * <h3 class="en-US">Getter method for attaches the file storage path</h3>
	 * <h3 class="zh-CN">附件文件的保存地址的Getter方法</h3>
	 *
	 * @return <span class="en-US">Attaches the file storage path</span>
	 * <span class="zh-CN">附件文件的保存地址</span>
	 */
	public String getStoragePath() {
		return this.storagePath;
	}

	/**
	 * <h3 class="en-US">Setter method for attaches the file storage path</h3>
	 * <h3 class="zh-CN">附件文件的保存地址的Setter方法</h3>
	 *
	 * @param storagePath <span class="en-US">Attaches the file storage path</span>
	 *                    <span class="zh-CN">附件文件的保存地址</span>
	 */
	public void setStoragePath(final String storagePath) {
		this.storagePath = storagePath;
	}

	/**
	 * <h3 class="en-US">Getter method for the key store path</h3>
	 * <h3 class="zh-CN">密钥库地址的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Key store path</span>
	 * <span class="zh-CN">密钥库地址</span>
	 */
	public String getStorePath() {
		return this.storePath;
	}

	/**
	 * <h3 class="en-US">Setter method for the key store path</h3>
	 * <h3 class="zh-CN">密钥库地址的 Setter 方法</h3>
	 *
	 * @param storePath <span class="en-US">Key store path</span>
	 *                  <span class="zh-CN">密钥库地址</span>
	 */
	public void setStorePath(final String storePath) {
		this.storePath = storePath;
	}

	/**
	 * <h3 class="en-US">Getter method for the key store password</h3>
	 * <h3 class="zh-CN">密钥库密码的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Key store password</span>
	 * <span class="zh-CN">密钥库密码</span>
	 */
	public String getStorePassword() {
		return this.storePassword;
	}

	/**
	 * <h3 class="en-US">Setter method for the key store password</h3>
	 * <h3 class="zh-CN">密钥库密码的 Setter 方法</h3>
	 *
	 * @param storePassword <span class="en-US">Key store password</span>
	 *                      <span class="zh-CN">密钥库密码</span>
	 */
	public void setStorePassword(final String storePassword) {
		this.storePassword = storePassword;
	}

	/**
	 * <h3 class="en-US">Getter method for the item alias name</h3>
	 * <h3 class="zh-CN">条目别名的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Item alias name</span>
	 * <span class="zh-CN">条目别名</span>
	 */
	public String getAliasName() {
		return this.aliasName;
	}

	/**
	 * <h3 class="en-US">Setter method for the item alias name</h3>
	 * <h3 class="zh-CN">条目别名的 Setter 方法</h3>
	 *
	 * @param aliasName <span class="en-US">Item alias name</span>
	 *                  <span class="zh-CN">条目别名</span>
	 */
	public void setAliasName(final String aliasName) {
		this.aliasName = aliasName;
	}

	/**
	 * <h3 class="en-US">Getter method for the private key password</h3>
	 * <h3 class="zh-CN">私钥密码的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Private key password</span>
	 * <span class="zh-CN">私钥密码</span>
	 */
	public String getKeyPassword() {
		return this.keyPassword;
	}

	/**
	 * <h3 class="en-US">Setter method for the private key password</h3>
	 * <h3 class="zh-CN">私钥密码的 Setter 方法</h3>
	 *
	 * @param keyPassword <span class="en-US">Private key password</span>
	 *                    <span class="zh-CN">私钥密码</span>
	 */
	public void setKeyPassword(final String keyPassword) {
		this.keyPassword = keyPassword;
	}

	/**
	 * <h3 class="en-US">Getter method for the last modified timestamp</h3>
	 * <h3 class="zh-CN">最后修改时间戳的Getter方法</h3>
	 *
	 * @return <span class="en-US">Last modified timestamp</span>
	 * <span class="zh-CN">最后修改时间戳</span>
	 */
	public long getLastModified() {
		return this.lastModified;
	}

	/**
	 * <h3 class="en-US">Setter method for the last modified timestamp</h3>
	 * <h3 class="zh-CN">最后修改时间戳的Setter方法</h3>
	 *
	 * @param lastModified <span class="en-US">Last modified timestamp</span>
	 *                     <span class="zh-CN">最后修改时间戳</span>
	 */
	public void setLastModified(final long lastModified) {
		this.lastModified = lastModified;
	}

	/**
	 * <h3 class="en-US">Getter method for the digital signature</h3>
	 * <h3 class="zh-CN">数字签名的Getter方法</h3>
	 *
	 * @return <span class="en-US">Digital Signature</span>
	 * <span class="zh-CN">数字签名</span>
	 */
	public String getSignature() {
		return this.signature;
	}

	/**
	 * <h3 class="en-US">Setter method for the digital signature</h3>
	 * <h3 class="zh-CN">数字签名的Setter方法</h3>
	 *
	 * @param signature <span class="en-US">Digital Signature</span>
	 *                  <span class="zh-CN">数字签名</span>
	 */
	public void setSignature(final String signature) {
		this.signature = signature;
	}

	/**
	 * <h2 class="en-US">Mail server configure information define</h2>
	 * <h2 class="zh-CN">邮件服务器配置信息定义</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Jul 31, 2021 19:09:18 $
	 */
	@OutputConfig
	@XmlType(name = "server_config", namespace = "https://nervousync.org/schemas/mail")
	@XmlAccessorType(XmlAccessType.NONE)
	public static final class ServerConfig implements Serializable {
		/**
		 * <span class="en-US">Serial version UID</span>
		 * <span class="zh-CN">序列化UID</span>
		 */
		@Serial
		private static final long serialVersionUID = -1768113760096890529L;
		/**
		 * <span class="en-US">Is send server configure</span>
		 * <span class="zh-CN">是发送服务器配置信息</span>
		 */
		private boolean sendConfig;
		/**
		 * <span class="en-US">Mail server domain name</span>
		 * <span class="zh-CN">邮件服务器域名</span>
		 */
		@XmlElement(name = "host_name")
		private String hostName;
		/**
		 * <span class="en-US">Mail server port</span>
		 * <span class="zh-CN">邮件服务器端口号</span>
		 */
		@XmlElement(name = "host_port")
		private int hostPort;
		/**
		 * <span class="en-US">Enumeration value of used secure protocol</span>
		 * <span class="zh-CN">使用的安全协议枚举值</span>
		 */
		@XmlElement(name = "secure_protocol")
		private SecureProtocol secureProtocol = SecureProtocol.NONE;
		/**
		 * <span class="en-US">Host server authenticates login</span>
		 * <span class="zh-CN">邮件服务器需要身份验证</span>
		 */
		@XmlElement(name = "auth_login")
		private boolean authLogin;
		/**
		 * <span class="en-US">Mail server protocol</span>
		 * <span class="zh-CN">邮件服务器协议</span>
		 */
		@XmlElement(name = "protocol")
		private MailProtocol protocolOption;
		/**
		 * <span class="en-US">Connection timeout(Unit: seconds)</span>
		 * <span class="zh-CN">连接超时时间（单位：秒）</span>
		 */
		@XmlElement(name = "connection_timeout")
		private int connectionTimeout = 5;
		/**
		 * <span class="en-US">Process timeout(Unit: seconds)</span>
		 * <span class="zh-CN">操作超时时间（单位：秒）</span>
		 */
		@XmlElement(name = "process_timeout")
		private int processTimeout = 5;
		/**
		 * <span class="en-US">Last modified timestamp</span>
		 * <span class="zh-CN">最后修改时间戳</span>
		 */
		@XmlElement(name = "last_modified")
		private long lastModified = Globals.DEFAULT_VALUE_LONG;

		/**
		 * <h3 class="en-US">Constructor method for ServerConfig</h3>
		 * <h3 class="zh-CN">ServerConfig构造方法</h3>
		 */
		public ServerConfig() {
			this(false);
		}

		/**
		 * <h3 class="en-US">Constructor method for ServerConfig</h3>
		 * <h3 class="zh-CN">ServerConfig构造方法</h3>
		 *
		 * @param sendConfig <span class="en-US">Is send server configure</span>
		 *                   <span class="zh-CN">是发送服务器配置信息</span>
		 */
		public ServerConfig(final boolean sendConfig) {
			this.hostName = Globals.DEFAULT_VALUE_STRING;
			this.sendConfig = sendConfig;
		}

		/**
		 * <h3 class="en-US">Getter method for is sent server configure</h3>
		 * <h3 class="zh-CN">是发送服务器配置信息的Getter方法</h3>
		 *
		 * @return <span class="en-US">Is send server configure</span>
		 * <span class="zh-CN">是发送服务器配置信息</span>
		 */
		public boolean isSendConfig() {
			return this.sendConfig;
		}

		/**
		 * <h3 class="en-US">Getter method for mail server domain name</h3>
		 * <h3 class="zh-CN">邮件服务器域名的Getter方法</h3>
		 *
		 * @return <span class="en-US">Mail server domain name</span>
		 * <span class="zh-CN">邮件服务器域名</span>
		 */
		public String getHostName() {
			return this.hostName;
		}

		/**
		 * <h3 class="en-US">Setter method for mail server domain name</h3>
		 * <h3 class="zh-CN">邮件服务器域名的Setter方法</h3>
		 *
		 * @param hostName <span class="en-US">Mail server domain name</span>
		 *                 <span class="zh-CN">邮件服务器域名</span>
		 */
		public void setHostName(final String hostName) {
			this.hostName = hostName;
		}

		/**
		 * <h3 class="en-US">Getter method for mail server port</h3>
		 * <h3 class="zh-CN">邮件服务器端口号的Getter方法</h3>
		 *
		 * @return <span class="en-US">Mail server port</span>
		 * <span class="zh-CN">邮件服务器端口号</span>
		 */
		public int getHostPort() {
			return this.hostPort;
		}

		/**
		 * <h3 class="en-US">Setter method for mail server port</h3>
		 * <h3 class="zh-CN">邮件服务器端口号的Setter方法</h3>
		 *
		 * @param hostPort <span class="en-US">Mail server port</span>
		 *                 <span class="zh-CN">邮件服务器端口号</span>
		 */
		public void setHostPort(final int hostPort) {
			this.hostPort = hostPort;
		}

		/**
		 * <h3 class="en-US">Getter method for the enumeration value of used secure protocol</h3>
		 * <h3 class="zh-CN">使用的安全协议枚举值的Getter方法</h3>
		 *
		 * @return <span class="en-US">Enumeration value of used secure protocol</span>
		 * <span class="zh-CN">使用的安全协议枚举值</span>
		 */
		public SecureProtocol getSecureProtocol() {
			return this.secureProtocol;
		}

		/**
		 * <h3 class="en-US">Setter method for the enumeration value of used secure protocol</h3>
		 * <h3 class="zh-CN">使用的安全协议枚举值的Setter方法</h3>
		 *
		 * @param secureProtocol <span class="en-US">Enumeration value of used secure protocol</span>
		 *                       <span class="zh-CN">使用的安全协议枚举值</span>
		 */
		public void setSecureProtocol(final SecureProtocol secureProtocol) {
			this.secureProtocol = secureProtocol;
		}

		/**
		 * <h3 class="en-US">Getter method for the host server authenticate login</h3>
		 * <h3 class="zh-CN">邮件服务器需要身份验证的Getter方法</h3>
		 *
		 * @return <span class="en-US">Host server authenticates login</span>
		 * <span class="zh-CN">邮件服务器需要身份验证</span>
		 */
		public boolean isAuthLogin() {
			return this.authLogin;
		}

		/**
		 * <h3 class="en-US">Setter method for the host server authenticate login</h3>
		 * <h3 class="zh-CN">邮件服务器需要身份验证的Setter方法</h3>
		 *
		 * @param authLogin <span class="en-US">Host server authenticates login</span>
		 *                  <span class="zh-CN">邮件服务器需要身份验证</span>
		 */
		public void setAuthLogin(final boolean authLogin) {
			this.authLogin = authLogin;
		}

		/**
		 * <h3 class="en-US">Getter method for mail server protocol</h3>
		 * <h3 class="zh-CN">邮件服务器协议的Getter方法</h3>
		 *
		 * @return <span class="en-US">Mail server protocol</span>
		 * <span class="zh-CN">邮件服务器协议</span>
		 */
		public MailProtocol getProtocolOption() {
			return this.protocolOption;
		}

		/**
		 * <h3 class="en-US">Setter method for mail server protocol</h3>
		 * <h3 class="zh-CN">邮件服务器协议的Setter方法</h3>
		 *
		 * @param protocolOption <span class="en-US">Mail server protocol</span>
		 *                       <span class="zh-CN">邮件服务器协议</span>
		 */
		public void setProtocolOption(final MailProtocol protocolOption) {
			this.protocolOption = protocolOption;
		}

		/**
		 * <h3 class="en-US">Getter method for connection timeout</h3>
		 * <h3 class="zh-CN">连接超时时间的Getter方法</h3>
		 *
		 * @return <span class="en-US">Connection timeout(Unit: seconds)</span>
		 * <span class="zh-CN">连接超时时间（单位：秒）</span>
		 */
		public int getConnectionTimeout() {
			return this.connectionTimeout;
		}

		/**
		 * <h3 class="en-US">Setter method for connection timeout</h3>
		 * <h3 class="zh-CN">连接超时时间的Setter方法</h3>
		 *
		 * @param connectionTimeout <span class="en-US">Connection timeout(Unit: seconds)</span>
		 *                          <span class="zh-CN">连接超时时间（单位：秒）</span>
		 */
		public void setConnectionTimeout(final int connectionTimeout) {
			this.connectionTimeout = connectionTimeout;
		}

		/**
		 * <h3 class="en-US">Getter method for process timeout</h3>
		 * <h3 class="zh-CN">操作超时时间的Getter方法</h3>
		 *
		 * @return <span class="en-US">Process timeout(Unit: seconds)</span>
		 * <span class="zh-CN">操作超时时间（单位：秒）</span>
		 */
		public int getProcessTimeout() {
			return this.processTimeout;
		}

		/**
		 * <h3 class="en-US">Setter method for process timeout</h3>
		 * <h3 class="zh-CN">操作超时时间的Setter方法</h3>
		 *
		 * @param processTimeout <span class="en-US">Process timeout(Unit: seconds)</span>
		 *                       <span class="zh-CN">操作超时时间（单位：秒）</span>
		 */
		public void setProcessTimeout(final int processTimeout) {
			this.processTimeout = processTimeout;
		}

		/**
		 * <h3 class="en-US">Getter method for the last modified timestamp</h3>
		 * <h3 class="zh-CN">最后修改时间戳的Getter方法</h3>
		 *
		 * @return <span class="en-US">Last modified timestamp</span>
		 * <span class="zh-CN">最后修改时间戳</span>
		 */
		public long getLastModified() {
			return this.lastModified;
		}

		/**
		 * <h3 class="en-US">Setter method for the last modified timestamp</h3>
		 * <h3 class="zh-CN">最后修改时间戳的Setter方法</h3>
		 *
		 * @param lastModified <span class="en-US">Last modified timestamp</span>
		 *                     <span class="zh-CN">最后修改时间戳</span>
		 */
		public void setLastModified(final long lastModified) {
			this.lastModified = lastModified;
		}
	}
}
