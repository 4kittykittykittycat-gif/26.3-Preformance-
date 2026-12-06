// Incari's Replay (features/replay) for the Rust build (ADR 0068, 0069, 0078): its module, settings
// and keys are the client's (`incari_core::modules`, the Java ids), and so is what it would write
// and read: the replay file's header and packet records, and the clock a replay plays by, as
// `incari.features.replay` has them, so files would pass between the two builds. Recording and
// watching need Horizon to hand a mod the connection's bytes in every phase and to let one play a
// connection from a file: it has neither hook yet (rust/README.md). No game types: rust/lib.rs
// tests it.

/// The module's id, as the Java client's profiles name it.
pub const ID: &str = "replay";

/// "IRPL": a replay file's first four bytes.
pub const MAGIC: u32 = 0x4952_504C;

/// The file format's version; a newer one is refused.
pub const VERSION: u16 = 1;

/// Where the header's length is, written in when the recording ends.
pub const LENGTH_OFFSET: usize = 4 + 2 + 4;

/// A packet record in the (deflated) body.
const PACKET: u8 = 1;
/// The end record.
const END: u8 = 2;

/// Which stage of the connection a packet came in.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Phase {
    Login,
    Configuration,
    Play,
}

impl Phase {
    /// How the file writes it.
    pub fn code(self) -> u8 {
        match self {
            Phase::Login => 0,
            Phase::Configuration => 1,
            Phase::Play => 2,
        }
    }

    /// The phase written as `code`.
    pub fn of(code: u8) -> Option<Phase> {
        match code {
            0 => Some(Phase::Login),
            1 => Some(Phase::Configuration),
            2 => Some(Phase::Play),
            _ => None,
        }
    }
}

/// What a replay file says about itself (Java's `ReplayHeader`).
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Header {
    pub protocol: i32,
    /// 0 while recording, and in a file never finished.
    pub length_millis: u32,
    pub started_at: i64,
    pub title: String,
    pub game_version: String,
    pub player: String,
}

/// Why a file can't be read, in the words the replay list shows.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Problem {
    NotAReplay,
    Newer,
    Damaged(&'static str),
    CutOff,
}

impl Problem {
    pub fn message(&self) -> &'static str {
        match self {
            Problem::NotAReplay => "Not a replay file",
            Problem::Newer => "Made by a newer Incari",
            Problem::Damaged(what) => what,
            Problem::CutOff => "Cut off",
        }
    }
}

impl Header {
    /// The header's bytes, as Java's `DataOutput` writes them (big-endian, modified UTF-8).
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(64);
        out.extend_from_slice(&MAGIC.to_be_bytes());
        out.extend_from_slice(&VERSION.to_be_bytes());
        out.extend_from_slice(&self.protocol.to_be_bytes());
        out.extend_from_slice(&self.length_millis.to_be_bytes());
        out.extend_from_slice(&self.started_at.to_be_bytes());
        for text in [&self.title, &self.game_version, &self.player] {
            write_utf(&mut out, &clip(text));
        }
        out
    }

    /// Reads a header from the start of `bytes`: it and how many bytes it took.
    pub fn decode(bytes: &[u8]) -> Result<(Header, usize), Problem> {
        let mut at = 0;
        let magic = u32::from_be_bytes(take(bytes, &mut at)?);
        if magic != MAGIC {
            return Err(Problem::NotAReplay);
        }
        let version = u16::from_be_bytes(take(bytes, &mut at)?);
        if version > VERSION {
            return Err(Problem::Newer);
        }
        let protocol = i32::from_be_bytes(take(bytes, &mut at)?);
        let length_millis = u32::from_be_bytes(take(bytes, &mut at)?);
        let started_at = i64::from_be_bytes(take(bytes, &mut at)?);
        let title = read_utf(bytes, &mut at)?;
        let game_version = read_utf(bytes, &mut at)?;
        let player = read_utf(bytes, &mut at)?;
        Ok((
            Header {
                protocol,
                length_millis,
                started_at,
                title,
                game_version,
                player,
            },
            at,
        ))
    }

    /// Whether the recording ended properly, so its length is known.
    pub fn finished(&self) -> bool {
        self.length_millis > 0
    }
}

fn clip(text: &str) -> String {
    // Java clips at 200 UTF-16 units; titles are short, so characters are close enough.
    text.chars().take(200).collect()
}

fn take<const N: usize>(bytes: &[u8], at: &mut usize) -> Result<[u8; N], Problem> {
    let end = *at + N;
    let slice = bytes.get(*at..end).ok_or(Problem::CutOff)?;
    *at = end;
    let mut out = [0; N];
    out.copy_from_slice(slice);
    Ok(out)
}

/// Java's modified UTF-8: UTF-16 units, NUL as two bytes, a u16 length first.
fn write_utf(out: &mut Vec<u8>, text: &str) {
    let mut body = Vec::with_capacity(text.len());
    for unit in text.encode_utf16() {
        match unit {
            0x0001..=0x007F => body.push(unit as u8),
            0x0000 | 0x0080..=0x07FF => {
                body.push(0xC0 | (unit >> 6) as u8);
                body.push(0x80 | (unit & 0x3F) as u8);
            }
            _ => {
                body.push(0xE0 | (unit >> 12) as u8);
                body.push(0x80 | ((unit >> 6) & 0x3F) as u8);
                body.push(0x80 | (unit & 0x3F) as u8);
            }
        }
    }
    out.extend_from_slice(&(body.len() as u16).to_be_bytes());
    out.extend_from_slice(&body);
}

fn read_utf(bytes: &[u8], at: &mut usize) -> Result<String, Problem> {
    let length = u16::from_be_bytes(take(bytes, at)?) as usize;
    let body = bytes.get(*at..*at + length).ok_or(Problem::CutOff)?;
    *at += length;
    let mut units = Vec::with_capacity(length);
    let mut i = 0;
    while i < body.len() {
        let b = body[i];
        let (unit, size) = if b & 0x80 == 0 {
            (b as u16, 1)
        } else if b & 0xE0 == 0xC0 && i + 1 < body.len() {
            (((b as u16 & 0x1F) << 6) | (body[i + 1] as u16 & 0x3F), 2)
        } else if b & 0xF0 == 0xE0 && i + 2 < body.len() {
            (
                ((b as u16 & 0x0F) << 12)
                    | ((body[i + 1] as u16 & 0x3F) << 6)
                    | (body[i + 2] as u16 & 0x3F),
                3,
            )
        } else {
            return Err(Problem::Damaged("Damaged replay (a name)"));
        };
        units.push(unit);
        i += size;
    }
    Ok(String::from_utf16_lossy(&units))
}

/// One record of the (inflated) body.
#[derive(Debug, PartialEq, Eq)]
pub enum Record<'a> {
    /// A packet `delta` milliseconds after the one before.
    Packet {
        delta: u32,
        phase: Phase,
        bytes: &'a [u8],
    },
    /// The end, at `length` milliseconds.
    End { length: u32 },
}

/// Appends a packet record to `out`.
pub fn write_packet(out: &mut Vec<u8>, delta: u32, phase: Phase, bytes: &[u8]) {
    out.push(PACKET);
    write_varint(out, delta.min(i32::MAX as u32));
    out.push(phase.code());
    write_varint(out, bytes.len() as u32);
    out.extend_from_slice(bytes);
}

/// Appends the end record.
pub fn write_end(out: &mut Vec<u8>, length: u32) {
    out.push(END);
    write_varint(out, length.min(i32::MAX as u32));
}

/// Reads the record at `at` in `body`, moving `at` past it. None at the end of what's there (a file
/// cut off ends there too).
pub fn read_record<'a>(body: &'a [u8], at: &mut usize) -> Result<Option<Record<'a>>, Problem> {
    let Some(&kind) = body.get(*at) else {
        return Ok(None);
    };
    let mut i = *at + 1;
    let record = match kind {
        END => match read_varint(body, &mut i) {
            Some(length) => Record::End { length },
            None => return Ok(None),
        },
        PACKET => {
            let Some(delta) = read_varint(body, &mut i) else {
                return Ok(None);
            };
            let Some(&code) = body.get(i) else {
                return Ok(None);
            };
            i += 1;
            let phase = Phase::of(code).ok_or(Problem::Damaged("Damaged replay (phase)"))?;
            let Some(size) = read_varint(body, &mut i) else {
                return Ok(None);
            };
            if size > 1 << 24 {
                return Err(Problem::Damaged("Damaged replay (a packet too big)"));
            }
            let Some(bytes) = body.get(i..i + size as usize) else {
                return Ok(None);
            };
            i += size as usize;
            Record::Packet {
                delta,
                phase,
                bytes,
            }
        }
        _ => return Err(Problem::Damaged("Damaged replay (record)")),
    };
    *at = i;
    Ok(Some(record))
}

fn write_varint(out: &mut Vec<u8>, value: u32) {
    let mut rest = value;
    while rest & !0x7F != 0 {
        out.push((rest & 0x7F) as u8 | 0x80);
        rest >>= 7;
    }
    out.push(rest as u8);
}

fn read_varint(bytes: &[u8], at: &mut usize) -> Option<u32> {
    let mut value = 0u32;
    for shift in (0..35).step_by(7) {
        let b = *bytes.get(*at)?;
        *at += 1;
        value |= ((b & 0x7F) as u32) << shift;
        if b & 0x80 == 0 {
            return Some(value);
        }
    }
    None
}

/// The speeds Faster and Slower step through.
pub const SPEEDS: [f32; 5] = [0.25, 0.5, 1.0, 2.0, 4.0];

/// The next speed from `speed`, up or down (Java's `ReplayClock.step`).
pub fn step(speed: f32, up: bool) -> f32 {
    if up {
        SPEEDS
            .iter()
            .copied()
            .find(|s| *s > speed + 1e-3)
            .unwrap_or(SPEEDS[SPEEDS.len() - 1])
    } else {
        SPEEDS
            .iter()
            .rev()
            .copied()
            .find(|s| *s < speed - 1e-3)
            .unwrap_or(SPEEDS[0])
    }
}

/// Where a replay being watched is (Java's `ReplayClock`): time runs with the real one times the
/// speed unless paused; a jump forward holds at its target until caught up; a jump back means
/// playing again from the start.
#[derive(Clone, Debug)]
pub struct Clock {
    position: f64,
    speed: f32,
    paused: bool,
    length: u64,
    target: Option<u64>,
    heard: u64,
}

impl Default for Clock {
    fn default() -> Self {
        Clock {
            position: 0.0,
            speed: 1.0,
            paused: false,
            length: 0,
            target: None,
            heard: 0,
        }
    }
}

impl Clock {
    pub fn start(&mut self, length: u64) {
        self.position = 0.0;
        self.heard = 0;
        self.target = None;
        self.paused = false;
        self.length = length;
    }

    pub fn know_length(&mut self, length: u64) {
        self.length = length;
        if length > 0 && self.position > length as f64 {
            self.position = length as f64;
        }
    }

    pub fn length(&self) -> u64 {
        self.length
    }

    pub fn position(&self) -> u64 {
        self.target.unwrap_or(self.position as u64)
    }

    pub fn paused(&self) -> bool {
        self.paused
    }

    pub fn set_paused(&mut self, paused: bool) {
        self.paused = paused;
    }

    pub fn speed(&self) -> f32 {
        self.speed
    }

    pub fn set_speed(&mut self, speed: f32) {
        self.speed = speed.clamp(SPEEDS[0], SPEEDS[SPEEDS.len() - 1]);
    }

    pub fn seeking(&self) -> bool {
        self.target.is_some()
    }

    /// Jumps to `millis`; true if that's back, and the caller plays again from the start.
    pub fn seek(&mut self, millis: u64) -> bool {
        let to = if self.length > 0 {
            millis.min(self.length)
        } else {
            millis
        };
        if to < self.heard {
            return true;
        }
        self.target = Some(to);
        false
    }

    pub fn restart_at(&mut self, millis: u64) {
        self.position = 0.0;
        self.heard = 0;
        self.target = Some(millis);
    }

    /// Moves on by `real` milliseconds and says up to when packets are due.
    pub fn advance(&mut self, real: u64) -> u64 {
        if self.target.is_none() && !self.paused {
            self.position += real as f64 * self.speed as f64;
            if self.length > 0 && self.position >= self.length as f64 {
                self.position = self.length as f64;
                self.paused = true;
            }
        }
        self.due()
    }

    pub fn due(&self) -> u64 {
        self.target.unwrap_or(self.position as u64)
    }

    pub fn heard(&mut self, millis: u64) {
        self.heard = self.heard.max(millis);
        if let Some(target) = self.target
            && self.heard >= target
        {
            self.position = target as f64;
            self.target = None;
        }
    }

    pub fn ran_out(&mut self) {
        if self.target.is_some() {
            self.position = self.heard as f64;
            self.target = None;
        }
        if self.length == 0 {
            self.length = self.heard;
        }
    }
}

/// "0:07", "12:34", "1:02:03".
pub fn format_time(millis: u64) -> String {
    let seconds = millis / 1000;
    let (hours, minutes, rest) = (seconds / 3600, seconds / 60 % 60, seconds % 60);
    if hours > 0 {
        format!("{hours}:{minutes:02}:{rest:02}")
    } else {
        format!("{minutes}:{rest:02}")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn header() -> Header {
        Header {
            protocol: 775,
            length_millis: 0,
            started_at: 1_765_000_000_000,
            title: "play.example.net".into(),
            game_version: "26.3".into(),
            player: "Steve".into(),
        }
    }

    #[test]
    fn the_header_reads_back_and_its_length_is_at_its_offset() {
        let mut bytes = header().encode();
        bytes[LENGTH_OFFSET..LENGTH_OFFSET + 4].copy_from_slice(&12_345u32.to_be_bytes());
        let (read, used) = Header::decode(&bytes).unwrap();
        assert_eq!(used, bytes.len());
        assert_eq!(read.length_millis, 12_345);
        assert!(read.finished());
        assert_eq!(read.title, "play.example.net");
    }

    #[test]
    fn the_header_is_javas_data_output() {
        let bytes = header().encode();
        assert_eq!(&bytes[..4], b"IRPL");
        assert_eq!(&bytes[4..6], &[0, 1]);
        // writeUTF: a u16 length, then the bytes.
        assert_eq!(&bytes[22..24], &[0, 16]);
        let mut odd = header();
        odd.player = "a\0é".into();
        let (read, _) = Header::decode(&odd.encode()).unwrap();
        assert_eq!(read.player, "a\0é");
    }

    #[test]
    fn refuses_what_isnt_a_replay_or_is_newer() {
        assert_eq!(
            Header::decode(b"PK\x03\x04\0\0\0\0").unwrap_err(),
            Problem::NotAReplay
        );
        let mut newer = header().encode();
        newer[5] = 2;
        assert_eq!(
            Header::decode(&newer).unwrap_err().message(),
            "Made by a newer Incari"
        );
    }

    #[test]
    fn records_read_back_in_order() {
        let mut body = Vec::new();
        write_packet(&mut body, 0, Phase::Login, &[1, 2, 3]);
        write_packet(&mut body, 300, Phase::Play, &[7; 200]);
        write_end(&mut body, 6_000);
        let mut at = 0;
        assert_eq!(
            read_record(&body, &mut at).unwrap(),
            Some(Record::Packet {
                delta: 0,
                phase: Phase::Login,
                bytes: &[1, 2, 3]
            })
        );
        match read_record(&body, &mut at).unwrap() {
            Some(Record::Packet {
                delta,
                phase,
                bytes,
            }) => {
                assert_eq!((delta, phase, bytes.len()), (300, Phase::Play, 200));
            }
            other => panic!("{other:?}"),
        }
        assert_eq!(
            read_record(&body, &mut at).unwrap(),
            Some(Record::End { length: 6_000 })
        );
        assert_eq!(read_record(&body, &mut at).unwrap(), None);
    }

    #[test]
    fn a_cut_off_record_ends_the_replay() {
        let mut body = Vec::new();
        write_packet(&mut body, 10, Phase::Play, &[1, 2, 3, 4]);
        body.truncate(body.len() - 2);
        let mut at = 0;
        assert_eq!(read_record(&body, &mut at).unwrap(), None);
        assert_eq!(at, 0);
    }

    #[test]
    fn the_clock_runs_pauses_and_jumps_as_javas() {
        let mut clock = Clock::default();
        clock.start(60_000);
        assert_eq!(clock.advance(1_000), 1_000);
        clock.set_speed(2.0);
        assert_eq!(clock.advance(1_000), 3_000);
        clock.set_paused(true);
        assert_eq!(clock.advance(5_000), 3_000);
        clock.set_paused(false);
        clock.heard(3_000);
        assert!(!clock.seek(30_000));
        assert_eq!(clock.advance(1_000), 30_000);
        clock.heard(30_000);
        assert!(!clock.seeking());
        assert!(clock.seek(5_000), "back: from the start again");
        clock.restart_at(5_000);
        clock.heard(5_000);
        assert_eq!(clock.position(), 5_000);
    }

    #[test]
    fn the_clock_pauses_at_the_end_and_learns_an_unknown_length() {
        let mut clock = Clock::default();
        clock.start(2_000);
        assert_eq!(clock.advance(9_000), 2_000);
        assert!(clock.paused());
        let mut open = Clock::default();
        open.start(0);
        open.seek(50_000);
        open.heard(12_000);
        open.ran_out();
        assert_eq!((open.position(), open.length()), (12_000, 12_000));
    }

    #[test]
    fn speeds_and_times_read_as_javas() {
        assert_eq!(step(1.0, true), 2.0);
        assert_eq!(step(4.0, true), 4.0);
        assert_eq!(step(0.25, false), 0.25);
        assert_eq!(step(1.0, false), 0.5);
        assert_eq!(format_time(7_900), "0:07");
        assert_eq!(format_time(754_000), "12:34");
        assert_eq!(format_time(3_723_000), "1:02:03");
    }
}
