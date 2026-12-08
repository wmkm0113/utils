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

package org.nervousync.xml.writer;

import org.nervousync.xml.adapters.CDataAdapter;

import javax.xml.namespace.NamespaceContext;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

/**
 * <h2 class="en-US">Cdata stream writer</h2>
 * <h2 class="zh-CN">CDATA 流式写入器</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.1.0 $Date: Jun 15, 2020 14:09:27 $
 */
public final class CDataStreamWriter implements XMLStreamWriter {

	/**
	 * <span class="en-US">XML stream writer</span>
	 * <span class="zh-CN">XML 流式写入器</span>
	 */
	private final XMLStreamWriter streamWriter;

	/**
	 * <h3 class="en-US">Constructor method for thr cdata stream writer</h3>
	 * <h3 class="zh-CN">CDATA 流式写入器的构造方法</h3>
	 *
	 * @param streamWriter <span class="en-US">XML stream writer</span>
	 *                     <span class="zh-CN">XML 流式写入器</span>
	 */
	public CDataStreamWriter(final XMLStreamWriter streamWriter) {
		this.streamWriter = streamWriter;
	}

	@Override
	public void writeStartElement(final String localName) throws XMLStreamException {
		this.streamWriter.writeStartElement(localName);
	}

	@Override
	public void writeStartElement(final String namespaceURI, final String localName) throws XMLStreamException {
		this.streamWriter.writeStartElement(namespaceURI, localName);
	}

	@Override
	public void writeStartElement(final String prefix, final String localName, final String namespaceURI)
			throws XMLStreamException {
		this.streamWriter.writeStartElement(prefix, localName, namespaceURI);
	}

	@Override
	public void writeEmptyElement(final String namespaceURI, final String localName) throws XMLStreamException {
		this.streamWriter.writeEmptyElement(namespaceURI, localName);
	}

	@Override
	public void writeEmptyElement(final String prefix, final String localName, final String namespaceURI)
			throws XMLStreamException {
		this.streamWriter.writeEmptyElement(prefix, localName, namespaceURI);
	}

	@Override
	public void writeEmptyElement(final String localName) throws XMLStreamException {
		this.streamWriter.writeEmptyElement(localName);
	}

	@Override
	public void writeEndElement() throws XMLStreamException {
		this.streamWriter.writeEndElement();
	}

	@Override
	public void writeEndDocument() throws XMLStreamException {
		this.streamWriter.writeEndDocument();
	}

	@Override
	public void close() throws XMLStreamException {
		this.streamWriter.close();
	}

	@Override
	public void flush() throws XMLStreamException {
		this.streamWriter.flush();
	}

	@Override
	public void writeAttribute(final String localName, final String value) throws XMLStreamException {
		this.streamWriter.writeAttribute(localName, value);
	}

	@Override
	public void writeAttribute(final String prefix, final String namespaceURI,
	                           final String localName, final String value) throws XMLStreamException {
		this.streamWriter.writeAttribute(prefix, namespaceURI, localName, value);
	}

	@Override
	public void writeAttribute(final String namespaceURI, final String localName, final String value)
			throws XMLStreamException {
		this.streamWriter.writeAttribute(namespaceURI, localName, value);
	}

	@Override
	public void writeNamespace(final String prefix, final String namespaceURI) throws XMLStreamException {
		this.streamWriter.writeNamespace(prefix, namespaceURI);
	}

	@Override
	public void writeDefaultNamespace(final String namespaceURI) throws XMLStreamException {
		this.streamWriter.writeDefaultNamespace(namespaceURI);
	}

	@Override
	public void writeComment(final String data) throws XMLStreamException {
		this.streamWriter.writeComment(data);
	}

	@Override
	public void writeProcessingInstruction(final String target) throws XMLStreamException {
		this.streamWriter.writeProcessingInstruction(target);
	}

	@Override
	public void writeProcessingInstruction(final String target, final String data) throws XMLStreamException {
		this.streamWriter.writeProcessingInstruction(target, data);
	}

	@Override
	public void writeCData(final String data) throws XMLStreamException {
		this.streamWriter.writeCData(data);
	}

	@Override
	public void writeDTD(final String dtd) throws XMLStreamException {
		this.streamWriter.writeDTD(dtd);
	}

	@Override
	public void writeEntityRef(final String name) throws XMLStreamException {
		this.streamWriter.writeEntityRef(name);
	}

	@Override
	public void writeStartDocument() throws XMLStreamException {
		this.streamWriter.writeStartDocument();
	}

	@Override
	public void writeStartDocument(final String version) throws XMLStreamException {
		this.streamWriter.writeStartDocument(version);
	}

	@Override
	public void writeStartDocument(final String encoding, final String version) throws XMLStreamException {
		this.streamWriter.writeStartDocument(encoding, version);
	}

	@Override
	public void writeCharacters(final String text) throws XMLStreamException {
		if (text.startsWith(CDataAdapter.CDATA_BEGIN) && text.endsWith(CDataAdapter.CDATA_END)) {
			this.writeCData(text.substring(CDataAdapter.CDATA_BEGIN.length(),
					text.length() - CDataAdapter.CDATA_END.length()));
		} else {
			this.streamWriter.writeCharacters(text);
		}
	}

	@Override
	public void writeCharacters(final char[] text, final int start, final int len) throws XMLStreamException {
		this.writeCharacters(new String(text, start, len));
	}

	@Override
	public String getPrefix(final String uri) throws XMLStreamException {
		return this.streamWriter.getPrefix(uri);
	}

	@Override
	public void setPrefix(final String prefix, final String uri) throws XMLStreamException {
		this.streamWriter.setPrefix(prefix, uri);
	}

	@Override
	public void setDefaultNamespace(final String uri) throws XMLStreamException {
		this.streamWriter.setDefaultNamespace(uri);
	}

	@Override
	public void setNamespaceContext(final NamespaceContext context) throws XMLStreamException {
		this.streamWriter.setNamespaceContext(context);
	}

	@Override
	public NamespaceContext getNamespaceContext() {
		return this.streamWriter.getNamespaceContext();
	}

	@Override
	public Object getProperty(final String name) throws IllegalArgumentException {
		return this.streamWriter.getProperty(name);
	}
}