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

package org.nervousync.utils.image;

import com.google.zxing.*;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageConfig;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import jakarta.annotation.Nonnull;
import org.nervousync.beans.image.CodeOptions;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.IOUtils;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.utils.logger.LoggerUtils;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Hashtable;
import java.util.Optional;

/**
 * <h2 class="en-US">Barcode Utilities</h2>
 * <span class="en-US">
 * <span>Current utilities implements features:</span>
 * <p>
 * One-dimensional barcode supports UPC-A, UPC-E, EAN-8, Code 39, Code 93 and other formats,
 * and two-dimensional barcode supports QR Code, Data Matrix, PDF 417, MaxiCode and other formats.
 * </p>
 *     <ul>Generate barcode information</ul>
 *     <ul>Parse barcode information in pictures</ul>
 * </span>
 * <h2 class="zh-CN">条码工具集</h2>
 * <span class="zh-CN">
 *     <span>此工具集实现以下功能:</span>
 *     <p>一维条码支持UPC-A，UPC-E，EAN-8，Code 39，Code 93等格式，二维条码支持QR Code，Data Matrix，PDF 417，MaxiCode等格式</p>
 *     <ul>生成条码信息</ul>
 *     <ul>解析图片中的条码信息</ul>
 * </span>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Nov 13, 2023 18:51:21 $
 */
public final class CodeUtils {

	/**
	 * <span class="en-US">Multilingual supported logger instance</span>
	 * <span class="zh-CN">多语言支持的日志对象</span>
	 */
	private static final LoggerUtils.Logger LOGGER = LoggerUtils.getLogger(CodeUtils.class);

	private static final int DEFAULT_CODE_BORDER_WIDTH = 5;
	private static final int DEFAULT_CODE_HEIGHT = 18;
	private static final int DEFAULT_CODE_CHARACTER_WIDTH = 12;

	/**
	 * <h3 class="en-US">Generate barcode images based on given information</h3>
	 * <h3 class="zh-CN">根据给定的信息生成条码图片</h3>
	 *
	 * @param contents    <span class="en-US">barcode content</span>
	 *                    <span class="zh-CN">条码内容</span>
	 * @param codeOptions <span class="en-US">barcode options</span>
	 *                    <span class="zh-CN">条码选项</span>
	 * @param savePath    <span class="en-US">Generate image saving address</span>
	 *                    <span class="zh-CN">生成图片保存地址</span>
	 * @return <span class="en-US">Generate result</span>
	 * <span class="zh-CN">生成结果</span>
	 */
	public static boolean generate(final String contents, final CodeOptions codeOptions, final String savePath) {
		if (codeOptions == null || codeOptions.getCodeHeight() <= 0 || codeOptions.getCodeWidth() <= 0) {
			return Boolean.FALSE;
		}

		try {
			int index = savePath.lastIndexOf(Globals.DEFAULT_PAGE_SEPARATOR);
			String homePath = savePath.substring(0, index);
			FileUtils.makeDir(homePath);
			return CodeUtils.generate(contents, codeOptions, new FileOutputStream(savePath));
		} catch (FileNotFoundException e) {
			if (LOGGER.isDebugEnabled()) {
				LOGGER.debug("Stack_Message_Error", e);
			}
		}

		return Boolean.FALSE;
	}

	/**
	 * <h3 class="en-US">Generate barcode images based on given information</h3>
	 * <h3 class="zh-CN">根据给定的信息生成条码图片</h3>
	 *
	 * @param contents     <span class="en-US">barcode content</span>
	 *                     <span class="zh-CN">条码内容</span>
	 * @param codeOptions  <span class="en-US">barcode options</span>
	 *                     <span class="zh-CN">条码选项</span>
	 * @param outputStream <span class="en-US">Image information output stream</span>
	 *                     <span class="zh-CN">图片信息输出流</span>
	 * @return <span class="en-US">Generate result</span>
	 * <span class="zh-CN">生成结果</span>
	 */
	public static boolean generate(final String contents, final CodeOptions codeOptions,
	                               final OutputStream outputStream) {
		return Optional.ofNullable(CodeUtils.generate(contents, codeOptions))
				.map(bufferedImage -> {
					try {
						ImageIO.write(bufferedImage, codeOptions == null ? "JPEG" : codeOptions.getFileFormat(),
								outputStream);
						return Boolean.TRUE;
					} catch (IOException e) {
						return Boolean.FALSE;
					}
				})
				.orElse(Boolean.FALSE);
	}

	/**
	 * <h3 class="en-US">Generate barcode images based on given information</h3>
	 * <h3 class="zh-CN">根据给定的信息生成条码图片</h3>
	 *
	 * @param contents    <span class="en-US">barcode content</span>
	 *                    <span class="zh-CN">条码内容</span>
	 * @param codeOptions <span class="en-US">barcode options</span>
	 *                    <span class="zh-CN">条码选项</span>
	 * @return <span class="en-US">Generated BufferedImage instance object</span>
	 * <span class="zh-CN">生成的BufferedImage实例对象</span>
	 */
	public static BufferedImage generate(@Nonnull final String contents, final CodeOptions codeOptions) {
		if (StringUtils.isEmpty(contents)) {
			return null;
		}

		if (codeOptions == null) {
			int width = contents.length() * DEFAULT_CODE_CHARACTER_WIDTH + DEFAULT_CODE_BORDER_WIDTH;
			BufferedImage bufferedImage = new BufferedImage(width, DEFAULT_CODE_HEIGHT, BufferedImage.TYPE_INT_RGB);
			Graphics graphics = bufferedImage.getGraphics();
			graphics.setColor(new Color(Globals.random(50) + 200, Globals.random(50) + 200, Globals.random(50) + 200));
			graphics.fillRect(0, 0, width, DEFAULT_CODE_HEIGHT);
			graphics.setFont(new Font("Monospaced", Font.BOLD, 20));
			graphics.setColor(new Color(Globals.random(80), Globals.random(80), Globals.random(80)));
			int length = contents.length();
			for (int i = 0; i < length; i++) {
				String code = contents.substring(i, i + 1);
				graphics.setColor(new Color(Globals.random(80), Globals.random(80), Globals.random(80)));
				graphics.drawString(code, 12 * i + 1 + Globals.random(2), 15);
				graphics.drawString(" ", 0, length * (i + 2));
			}

			int noisePoint = 5 * length;
			for (int i = 0; i < noisePoint; i++) {
				graphics.setColor(new Color(Globals.random(255), Globals.random(255), Globals.random(255)));
				graphics.drawOval(Globals.random(width), Globals.random(DEFAULT_CODE_HEIGHT), 1, 1);
			}
			graphics.dispose();

			return bufferedImage;
		}

		if (codeOptions.getCodeHeight() <= Globals.INITIALIZE_INT_VALUE
				|| codeOptions.getCodeWidth() <= Globals.INITIALIZE_INT_VALUE) {
			return null;
		}

		try {
			Hashtable<EncodeHintType, Object> hints = new Hashtable<>();

			switch (codeOptions.getCodeFormat()) {
				case QR_CODE:
					hints.put(EncodeHintType.ERROR_CORRECTION, codeOptions.getErrorLevel());
					break;
				case AZTEC:
					hints.put(EncodeHintType.ERROR_CORRECTION, codeOptions.getCorrectionLevel());
					break;
			}
			hints.put(EncodeHintType.CHARACTER_SET, codeOptions.getEncoding());

			BitMatrix bitMatrix = new MultiFormatWriter().encode(contents, codeOptions.getCodeFormat(),
					codeOptions.getCodeWidth(), codeOptions.getCodeHeight(), hints);
			BufferedImage bufferedImage;
			if (BarcodeFormat.QR_CODE.equals(codeOptions.getCodeFormat())) {
				bufferedImage = MatrixToImageWriter.toBufferedImage(bitMatrix);
				new BufferedImage(codeOptions.getCodeWidth(), codeOptions.getCodeHeight(), BufferedImage.TYPE_INT_RGB);
				for (int x = 0; x < bitMatrix.getWidth(); x++) {
					for (int y = 0; y < bitMatrix.getHeight(); y++) {
						bufferedImage.setRGB(x, y,
								bitMatrix.get(x, y) ? codeOptions.getOnColor().getRGB() : codeOptions.getOffColor().getRGB());
					}
				}
				if (codeOptions.getMarkOptions() != null) {
					ImageUtils.markImage(bufferedImage, codeOptions.getMarkOptions());
				}
			} else {
				bufferedImage = MatrixToImageWriter.toBufferedImage(bitMatrix,
						new MatrixToImageConfig(codeOptions.getOnColor().getRGB(), codeOptions.getOffColor().getRGB()));
			}
			return bufferedImage;
		} catch (Exception e) {
			if (LOGGER.isDebugEnabled()) {
				LOGGER.debug("Stack_Message_Error", e);
			}
		}
		return null;
	}

	/**
	 * <h3 class="en-US">Parse the barcode information in the given image binary information</h3>
	 * <h3 class="zh-CN">解析给定的图片二进制信息中的条码信息</h3>
	 *
	 * @param imageBytes <span class="en-US">The binary data of the image</span>
	 *                   <span class="zh-CN">图片的二进制数据</span>
	 * @param encoding   <span class="en-US">Data information encoding set</span>
	 *                   <span class="zh-CN">数据信息编码集</span>
	 * @return <span class="en-US">Parsed data information, if an error occurs, <code>null</code> is returned</span>
	 * <span class="zh-CN">解析的数据信息，如果出错则返回<code>null</code></span>
	 */
	public static String parse(final byte[] imageBytes, final String encoding) {
		if (imageBytes != null && imageBytes.length > 0) {
			return CodeUtils.parse(new ByteArrayInputStream(imageBytes), encoding);
		}
		return null;
	}

	/**
	 * <h3 class="en-US">Parse the barcode information in the given input stream</h3>
	 * <h3 class="zh-CN">解析给定的输入流中的条码信息</h3>
	 *
	 * @param inputStream <span class="en-US">Input stream instance object</span>
	 *                    <span class="zh-CN">输入流实例对象</span>
	 * @param encoding    <span class="en-US">Data information encoding set</span>
	 *                    <span class="zh-CN">数据信息编码集</span>
	 * @return <span class="en-US">Parsed data information, if an error occurs, <code>null</code> is returned</span>
	 * <span class="zh-CN">解析的数据信息，如果出错则返回<code>null</code></span>
	 */
	public static String parse(final InputStream inputStream, final String encoding) {
		if (inputStream != null) {
			try {
				return CodeUtils.parse(ImageIO.read(inputStream), encoding);
			} catch (IOException e) {
				if (LOGGER.isDebugEnabled()) {
					LOGGER.debug("Stack_Message_Error", e);
				}
			} finally {
				IOUtils.closeStream(inputStream);
			}
		}
		return null;
	}

	/**
	 * <h3 class="en-US">Parse the barcode information in the given BufferedImage instance object</h3>
	 * <h3 class="zh-CN">解析给定的BufferedImage实例对象中的条码信息</h3>
	 *
	 * @param bufferedImage <span class="en-US">BufferedImage instance object</span>
	 *                      <span class="zh-CN">BufferedImage实例对象</span>
	 * @param encoding      <span class="en-US">Data information encoding set</span>
	 *                      <span class="zh-CN">数据信息编码集</span>
	 * @return <span class="en-US">Parsed data information, if an error occurs, <code>null</code> is returned</span>
	 * <span class="zh-CN">解析的数据信息，如果出错则返回<code>null</code></span>
	 */
	public static String parse(final BufferedImage bufferedImage, final String encoding) {
		String decodeResult = null;
		if (bufferedImage != null) {
			try {
				LuminanceSource luminanceSource = new BufferedImageLuminanceSource(bufferedImage);
				BinaryBitmap binaryBitmap = new BinaryBitmap(new HybridBinarizer(luminanceSource));

				Hashtable<DecodeHintType, Object> hints = new Hashtable<>();
				if (StringUtils.isEmpty(encoding)) {
					hints.put(DecodeHintType.CHARACTER_SET, Globals.DEFAULT_ENCODING);
				} else {
					hints.put(DecodeHintType.CHARACTER_SET, encoding);
				}

				Result result = new MultiFormatReader().decode(binaryBitmap, hints);
				decodeResult = result.getText();
			} catch (Exception e) {
				if (LOGGER.isDebugEnabled()) {
					LOGGER.debug("Stack_Message_Error", e);
				}
			}
		}
		return decodeResult;
	}
}
