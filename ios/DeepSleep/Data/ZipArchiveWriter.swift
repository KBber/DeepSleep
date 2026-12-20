import Foundation

/// Minimal ZIP writer using the store method so a night of WAV clips can be shared without extra libraries.
enum ZipArchiveWriter {
    static func write(zipURL: URL, files: [(name: String, data: Data)]) throws {
        var archive = Data()
        var central = Data()
        var offset: UInt32 = 0

        for file in files {
            let nameData = Data(file.name.utf8)
            let crc = crc32(file.data)
            let size = UInt32(file.data.count)

            var local = Data()
            local.append(contentsOf: [0x50, 0x4b, 0x03, 0x04])
            local.append(le16: 20)
            local.append(le16: 0)
            local.append(le16: 0)
            local.append(le16: 0)
            local.append(le16: 0)
            local.append(le32: crc)
            local.append(le32: size)
            local.append(le32: size)
            local.append(le16: UInt16(nameData.count))
            local.append(le16: 0)
            local.append(nameData)
            local.append(file.data)
            archive.append(local)

            var entry = Data()
            entry.append(contentsOf: [0x50, 0x4b, 0x01, 0x02])
            entry.append(le16: 20)
            entry.append(le16: 20)
            entry.append(le16: 0)
            entry.append(le16: 0)
            entry.append(le16: 0)
            entry.append(le16: 0)
            entry.append(le32: crc)
            entry.append(le32: size)
            entry.append(le32: size)
            entry.append(le16: UInt16(nameData.count))
            entry.append(le16: 0)
            entry.append(le16: 0)
            entry.append(le16: 0)
            entry.append(le16: 0)
            entry.append(le32: 0)
            entry.append(le32: offset)
            entry.append(nameData)
            central.append(entry)

            offset += UInt32(local.count)
        }

        let centralOffset = UInt32(archive.count)
        archive.append(central)
        archive.append(contentsOf: [0x50, 0x4b, 0x05, 0x06])
        archive.append(le16: 0)
        archive.append(le16: 0)
        archive.append(le16: UInt16(files.count))
        archive.append(le16: UInt16(files.count))
        archive.append(le32: UInt32(central.count))
        archive.append(le32: centralOffset)
        archive.append(le16: 0)

        try archive.write(to: zipURL, options: .atomic)
    }

    private static func crc32(_ data: Data) -> UInt32 {
        var crc: UInt32 = 0xffffffff
        for byte in data {
            crc ^= UInt32(byte)
            for _ in 0..<8 {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xedb88320 : crc >> 1
            }
        }
        return crc ^ 0xffffffff
    }
}

private extension Data {
    mutating func append(le16 value: UInt16) {
        var v = value.littleEndian
        Swift.withUnsafeBytes(of: &v) { append(contentsOf: $0) }
    }

    mutating func append(le32 value: UInt32) {
        var v = value.littleEndian
        Swift.withUnsafeBytes(of: &v) { append(contentsOf: $0) }
    }
}
