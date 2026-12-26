package com.rijz.soundsync.core;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class ZipExtractor {
	private static final long DEFAULT_MAX_BYTES = 1024L * 1024L * 1024L;
	private static final int DEFAULT_MAX_ENTRIES = 10_000;

	private ZipExtractor() {
	}

	public static int extract(byte[] zipBytes, Path dst) throws IOException {
		return extract(zipBytes, dst, DEFAULT_MAX_BYTES, DEFAULT_MAX_ENTRIES);
	}

	public static Path extractSingleFile(byte[] zipBytes, String fileName, Path dstFile, long maxBytes)
			throws IOException {
		Path outTarget = dstFile.toAbsolutePath().normalize();
		byte[] buf = new byte[16 * 1024];
		try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (entry.isDirectory()) {
					zis.closeEntry();
					continue;
				}
				String name = entry.getName().replace('\\', '/');
				if (name.contains("..")) {
					throw new IOException("Unsafe path in ZIP: " + name);
				}
				String base = name.substring(name.lastIndexOf('/') + 1);
				if (base.equalsIgnoreCase(fileName)) {
					Path parent = outTarget.getParent();
					if (parent != null) {
						Files.createDirectories(parent);
					}
					long written = 0L;
					try (OutputStream out = Files.newOutputStream(outTarget)) {
						int n;
						while ((n = zis.read(buf)) != -1) {
							written += n;
							if (written > maxBytes) {
								throw new IOException("ZIP entry exceeded size limit");
							}
							out.write(buf, 0, n);
						}
					}
					zis.closeEntry();
					return outTarget;
				}
				zis.closeEntry();
			}
		}
		throw new IOException(fileName + " not found in archive");
	}

	public static int extract(byte[] zipBytes, Path dst, long maxBytes, int maxEntries) throws IOException {
		Path root = dst.toAbsolutePath().normalize();
		Files.createDirectories(root);

		int count = 0;
		long writtenTotal = 0L;
		byte[] buf = new byte[16 * 1024];

		try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (++count > maxEntries) {
					throw new IOException("ZIP archive has too many entries");
				}
				String name = entry.getName();
				Path target = root.resolve(name).normalize();
				if (!target.startsWith(root)) {
					throw new IOException("Unsafe path in ZIP: " + name);
				}
				if (entry.isDirectory()) {
					Files.createDirectories(target);
					zis.closeEntry();
					continue;
				}
				Path parent = target.getParent();
				if (parent != null) {
					Files.createDirectories(parent);
				}
				try (OutputStream out = Files.newOutputStream(target)) {
					int n;
					while ((n = zis.read(buf)) != -1) {
						writtenTotal += n;
						if (writtenTotal > maxBytes) {
							throw new IOException("ZIP archive exceeded size limit");
						}
						out.write(buf, 0, n);
					}
				}
				zis.closeEntry();
			}
		}
		return count;
	}
}
