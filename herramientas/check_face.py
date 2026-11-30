import argparse
import struct
import zlib
from pathlib import Path


def read_varint(payload, offset):
    value = shift = 0
    while True:
        byte = payload[offset]
        offset += 1
        value |= (byte & 127) << shift
        if byte < 128:
            return value, offset
        shift += 7


def fields(payload):
    offset = 0
    while offset < len(payload):
        key, offset = read_varint(payload, offset)
        if key & 7 == 0:
            value, offset = read_varint(payload, offset)
        else:
            assert key & 7 == 2, key
            length, offset = read_varint(payload, offset)
            value = payload[offset:offset + length]
            assert len(value) == length
            offset += length
        yield key >> 3, value


def unpack_file(payload, expected_id):
    magic, version, face_id, file_size, count = struct.unpack_from('<4s4I', payload)
    assert (magic, version, face_id, file_size) == (b'lqsw', 7, expected_id, len(payload) - 36)
    result = {}
    cursor = 36 + 44 * count
    directory_checksum, = struct.unpack_from('<I', payload, 20)
    assert zlib.crc32(payload[:20] + payload[36:cursor]) == directory_checksum
    for index in range(count):
        name, start, size, checksum = struct.unpack_from('<32sIII', payload, 36 + index * 44)
        assert start == cursor
        entry = payload[start:start + size]
        assert len(entry) == size
        assert zlib.crc32(entry) == checksum
        result[name.rstrip(b'\0')] = entry
        cursor += size
    assert cursor == len(payload)
    return result


parser = argparse.ArgumentParser(description='Valida una edición de Linterna Verde compilada con EasyFace.')
parser.add_argument('archivo', type=Path)
parser.add_argument('--id', type=int, default=30934, help='ID esperado en la cabecera y en los recursos')
parser.add_argument('--calorias', action='store_true', help='Comprueba la fuente de calorías activas de la edición Reactor')
args = parser.parse_args()
entries = unpack_file(args.archivo.read_bytes(), args.id)
assert b'.//entry_07_ES_ES.bin' in entries
resource = entries[b'.//resource.bin']
assert resource[:4] == b'wfxm'
assert resource[8:32].split(b'\0', 1)[0] == str(args.id).encode('ascii')
cfg_size, map_size, blob_size = struct.unpack_from('<III', resource, 40)
assert 64 + cfg_size + map_size + blob_size == len(resource)
for idx in range(1, 6):
    start, length, width, height, pixel_format = struct.unpack_from('<IIHHH', resource, 64 + cfg_size + idx * 16)
    assert (width, height, pixel_format) == (390, 450, 261)
    assert 64 + cfg_size + map_size <= start < start + length <= len(resource)

num_sources = [11, 14, 29, 25, 100]
if args.calorias:
    num_sources.append(109)
num_sources.append(218)
screens = [record for field, record in fields(resource[64:64 + cfg_size]) if field == 2]
assert len(screens) == 5
for screen in screens:
    data_sources = []
    widgets = [dict(fields(record)) for field, record in fields(screen) if field == 5]
    assert widgets[0][2] == 1
    for widget in widgets[1:]:
        if widget[2] == 4:
            numeric = dict(fields(widget[7]))
        else:
            assert widget[2] == 20
            container = dict(fields(widget[15]))
            numeric = dict(fields(dict(fields(container[10]))[7]))
        data_sources.append(numeric[5])
    assert data_sources == num_sources, data_sources
print(f'{len(entries)} checksums correctos, 5 vistas previas de 390 × 450 y {len(num_sources)} campos dinámicos verificados.')
