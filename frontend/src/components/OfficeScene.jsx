/* Bảng màu của tranh: họ màu xanh của giao diện, thêm ánh đèn và màu da */
const WALL = "var(--green-800)";
const DEEP = "var(--green-900)";
const LEAF = "var(--green-600)";
const MINT = "var(--green-300)";
const PALE = "var(--green-100)";
const PAPER = "var(--paper)";
const LIGHT = "#f8e0a8";
const LIGHT_SOFT = "#fcefcf";
const WOOD = "#b98a55";
const SKY_CITY = "#104532";
const HAIR = "#1c2b24";
const SKIN = "#eebd95";
const SKIN_TAN = "#d79c70";

const FRINGE = "M-10.5-5C-12-20-5-21 1-20.500 9-21 12-14 10.500-5 9.500-10 7-12.500 3-12.500-2-11.500-7-13-8.500-10-9.500-9-10-7-10.500-5Z";
const PARTED = "M-10.500-3C-13-22 13-22 10.500-3 8-6 3-9 1-13-1-9-7-6-10.500-3Z";

/** Người nhìn từ thắt lưng trở lên; gốc toạ độ ở cằm. `arm` là đường vẽ cánh tay, kết thúc ở bàn tay [x, y] */
function Person({ x, y = 42, hair = "short", shirt = LEAF, skin = SKIN, arm, hand, children }) {
    return (
        <g transform={`translate(${x} ${y})`}>
            {hair === "long" && <path d="M-12 11C-15-23 15-23 12 11 7 14-7 14-12 11Z" fill={HAIR} />}
            {hair === "bun" && <circle cy="-21" r="5.500" fill={HAIR} />}
            <path d="M-21 60V25C-21 15-13 12-5 10H5C13 12 21 15 21 25V60Z" fill={shirt} />
            <path d="M-4.500 0H4.500V10L0 16-4.500 10Z" fill={skin} />
            <ellipse cy="-5" rx="9.500" ry="11" fill={skin} />
            <path d={hair === "short" ? FRINGE : PARTED} fill={HAIR} />
            {children}
            {arm && <path d={arm} fill="none" stroke={shirt} strokeWidth="8" strokeLinecap="round" strokeLinejoin="round" />}
            {hand && <circle cx={hand[0]} cy={hand[1]} r="4.500" fill={skin} />}
        </g>
    );
}

function Plant({ x, y, scale = 1 }) {
    return (
        <g transform={`translate(${x} ${y}) scale(${scale})`}>
            <path d="M0 0C-3-12-14-16-17-27-6-26 0-16 0 0ZM0 0C3-12 14-16 17-27 6-26 0-16 0 0ZM0 0C-7-14-5-28 0-37 5-28 7-14 0 0Z" fill={LEAF} />
            <path d="M-9-2H9L7 14H-7Z" fill={PAPER} />
        </g>
    );
}

const Desk = () => <rect y="78" width="104" height="10" fill={WOOD} />;

const Laptop = ({ x }) => (
    <g transform={`translate(${x} 78)`}>
        <path d="M-17-23H17L19 0H-19Z" fill={MINT} />
        <circle cy="-11" r="2.500" fill={PAPER} />
    </g>
);

const Lamp = ({ x }) => (
    <g fill={LEAF}>
        <rect x={x - 0.75} width="1.500" height="14" />
        <path d={`M${x - 11} 24C${x - 11} 10 ${x + 11} 10 ${x + 11} 24Z`} />
    </g>
);

const Blinds = ({ height }) => (
    <g>
        <rect width="104" height={height} fill={PALE} />
        {Array.from({ length: Math.floor(height / 7) }, (_, i) => (
            <rect key={i} y={i * 7 + 6} width="104" height="1.250" fill={MINT} />
        ))}
    </g>
);

/* Mỗi ô cửa rộng 104, cao 88. null là phòng đã tắt đèn */
const ROOMS = [
    // Tầng 5
    <><Lamp x={24} /><Person x={62} hair="long" shirt={PAPER} /><Desk /><Laptop x={62} /></>,
    <><Blinds height={35} /><Plant x={27} y={75.4} scale={0.9} /><Plant x={74} y={78.2} scale={0.7} /></>,
    <>
        <g transform="translate(14 12)">
            <rect width="42" height="34" fill={PAPER} />
            <path d="M7 28V19H13V28ZM18 28V13H24V28ZM29 28V7H35V28Z" fill={LEAF} />
        </g>
        <Person x={76} skin={SKIN_TAN} shirt={WALL} arm="M-16 22L-27 14-25 2" hand={[-25, -2]} />
    </>,
    // Tầng 4
    null,
    <>
        <Person x={31} hair="bun" shirt={LEAF} arm="M15 24L22 34 14 38" hand={[12, 37]} />
        <Person x={76} y={38} skin={SKIN_TAN} shirt={PAPER} arm="M-15 26L-21 38-12 36" hand={[-10, 35]}>
            <path d="M0 16L-3 20 0 40 3 20Z" fill={WALL} />
        </Person>
    </>,
    <>
        <g transform="translate(66 12)">
            <rect width="24" height="30" fill={PAPER} />
            <rect width="24" height="8" fill={LEAF} />
            <path d="M5 14H19M5 19H19M5 24H13" stroke={MINT} strokeWidth="2" />
        </g>
        <Person x={36} shirt={WALL} /><Desk /><Laptop x={36} /><Plant x={84} y={70.3} scale={0.55} />
    </>,
    // Tầng 3
    <>
        <Plant x={26} y={74} />
        <Person x={74} hair="long" shirt={MINT} arm="M-15 24L-24 32-28 22" hand={[-29, 19]}>
            <g transform="translate(-33 15)" fill={WALL}><path d="M-6-5H6V7H-6Z" /><path d="M-6 3L-15-6-13-8-6-2Z" /></g>
        </Person>
    </>,
    <><Lamp x={80} /><Person x={44} skin={SKIN_TAN} shirt={LEAF}>
        <path d="M-10.500-7C-13-24 13-24 10.500-7" fill="none" stroke={WALL} strokeWidth="2.500" />
        <path d="M-12-9H-8V1H-12ZM8-9H12V1H8Z" fill={WALL} stroke={WALL} strokeLinejoin="round" />
        <path d="M-10 1C-9 6-6 4-3 2" fill="none" stroke={WALL} strokeWidth="1.500" strokeLinecap="round" />
    </Person><Desk /><Laptop x={44} /></>,
    <>
        <Blinds height={49} />
        <g fill={HAIR}>
            <path d="M42 88C40 72 46 66 50 63L49 53 54 57H60L65 53 64 63C70 67 73 76 71 88Z" />
            <path d="M70 84C82 86 86 78 82 70" fill="none" stroke={HAIR} strokeWidth="4" strokeLinecap="round" />
        </g>
    </>,
    // Tầng 2
    <>
        <g fill={WOOD}><rect x="12" y="24" width="34" height="3" /><rect x="12" y="48" width="34" height="3" /></g>
        <path d="M14 10H19V24H14ZM25 8H29V24H25ZM35 12H41V24H35ZM18 34H23V48H18ZM30 36H36V48H30Z" fill={LEAF} />
        <path d="M20 7H24V24H20ZM30 11H34V24H30ZM13 36H17V48H13ZM24 33H29V48H24Z" fill={PAPER} />
        <Person x={74} hair="bun" shirt={WALL} skin={SKIN_TAN} arm="M-15 25L-20 35-10 24" hand={[-8, 21]}>
            <path d="M-12 13H-3V23H-12Z" fill={PAPER} />
        </Person>
    </>,
    <><Lamp x={22} /><Person x={60} shirt={PAPER} /><Desk /><Laptop x={60} /></>,
    null,
];

// Con mèo bên cửa sổ
const CAT_ROOM = 8;

/** Một ô cửa của tranh, cho trang trống. lit: phòng sáng đèn có con mèo, ngược lại là phòng tắt đèn */
export const OfficeWindow = ({ lit = true }) => (
    <svg className="empty-window" viewBox="-10 -4 124 104" aria-hidden="true">
        <rect x="-4" y="-4" width="112" height="96" fill={WALL} />
        <rect width="104" height="88" fill={lit ? LIGHT : DEEP} />
        <path d={lit ? "M0 0H62L20 88H0Z" : "M58 0H78L36 88H16ZM86 0H92L50 88H44Z"} fill={lit ? LIGHT_SOFT : WALL} opacity="0.7" />
        {lit && ROOMS[CAT_ROOM]}
        <rect x="-10" y="92" width="124" height="6" fill={MINT} />
    </svg>
);

const COLUMNS = 3;

function Window({ room, index }) {
    const column = index % COLUMNS;
    const floor = Math.floor(index / COLUMNS);
    const x = 142 + column * 126;
    const y = 170 + floor * 122;
    return (
        <g transform={`translate(${x} ${y})`}>
            <g clipPath="url(#office-window)">
                <rect width="104" height="88" fill={DEEP} />
                <path d="M58 0H78L36 88H16ZM86 0H92L50 88H44Z" fill={WALL} opacity="0.7" />
                {/* Thứ tự bật đèn nhảy cóc giữa các ô, không quét đều từ trên xuống */}
                {room && (
                    <g className="office-room" style={{ "--turn": (index * 5) % 12 }}>
                        <rect width="104" height="88" fill={LIGHT} />
                        <path d="M0 0H62L20 88H0Z" fill={LIGHT_SOFT} opacity="0.6" />
                        {room}
                    </g>
                )}
            </g>
            <rect x="-6" y="88" width="116" height="6" fill={MINT} />
        </g>
    );
}

/** Dãy nhà phía sau, lặp sang hai bên để lấp kín khung rộng */
const Skyline = ({ x }) => (
    <g transform={`translate(${x} 0)`}>
        <path d="M0 800V520H90V430H190V590H250V480H262V450H330V480H342V640H420V540H520V800Z" fill={SKY_CITY} />
        <path d="M112 456H128V476H112ZM150 456H166V476H150ZM112 500H128V520H112ZM22 548H38V568H22ZM280 506H296V526H280ZM310 550H326V570H310ZM446 570H462V590H446ZM480 612H496V632H480Z" fill={WALL} />
    </g>
);

const Tree = ({ x, scale = 1 }) => (
    <g transform={`translate(${x} 800) scale(${scale})`}>
        <path d="M-4 0V-90H4V0Z" fill={WOOD} />
        <path d="M0-60C-34-58-50-82-40-104-52-130-30-156-10-152 6-172 38-160 38-136 56-122 50-92 36-84 30-66 14-58 0-60Z" fill={LEAF} />
        <path d="M0-52V-118M0-78L18-98M0-92L-16-110" fill="none" stroke={WALL} strokeWidth="3" strokeLinecap="round" />
    </g>
);

const Scooter = () => (
    <g transform="translate(30 800)">
        <path d="M14-18H50C52-34 62-40 74-40L70-62" fill="none" stroke={MINT} strokeWidth="7" strokeLinecap="round" strokeLinejoin="round" />
        <path d="M2-22C2-40 14-46 38-44L46-18H8Z" fill={PAPER} />
        <path d="M4-46C14-52 32-52 42-47L40-42H6Z" fill={HAIR} />
        <path d="M68-60C76-54 80-34 86-22L76-20C70-30 64-44 64-58Z" fill={PAPER} />
        <path d="M62-66L74-62" stroke={HAIR} strokeWidth="4" strokeLinecap="round" />
        <circle cx="77" cy="-52" r="4" fill={LIGHT} />
        {[14, 84].map((x) => <circle key={x} cx={x} cy="-13" r="10" fill={MINT} stroke={HAIR} strokeWidth="6" />)}
    </g>
);

/* Mây có toạ độ y âm chỉ thấy được khi khung cao hơn tranh, như trên máy tính bảng dựng đứng */
const CLOUDS = [[-130, 150], [560, 200], [-60, -190], [40, -90], [430, -300], [380, -90], [-420, 90], [860, 110]];

/** Tranh trang đăng nhập: toà văn phòng lúc chiều tối, mỗi ô cửa sáng đèn là một người đang làm việc */
export function OfficeScene() {
    return (
        <svg className="office" viewBox="0 0 640 860" preserveAspectRatio="xMidYMax meet" aria-hidden="true">
            <clipPath id="office-window"><rect width="104" height="88" /></clipPath>

            <circle cx="588" cy="62" r="27" fill={LIGHT_SOFT} />
            {CLOUDS.map(([x, y]) => (
                <path key={x} transform={`translate(${x} ${y})`} d="M0 24A12 12 0 0 1 12 0H46A14 14 0 0 1 74-8 16 16 0 0 1 102 0H128A12 12 0 0 1 128 24Z" fill={SKY_CITY} />
            ))}
            {[-1580, -1060, -540, -20, 500, 1020, 1540].map((x) => <Skyline key={x} x={x} />)}
            <rect x="-2000" y="800" width="4640" height="1000" fill={WALL} />
            <rect x="-2000" y="800" width="4640" height="5" fill={LEAF} />

            {/* Sân thượng: bồn nước inox, giàn cây */}
            <g>
                <path d="M160 140V112M212 140V112" stroke={MINT} strokeWidth="5" />
                <rect x="150" y="74" width="72" height="40" rx="12" fill={PALE} />
                <path d="M170 74V114M202 74V114" stroke={MINT} strokeWidth="3" />
                <path d="M364 140V84M484 140V84M350 84H498" fill="none" stroke={WOOD} strokeWidth="5" />
                <path d="M352 84C356 70 372 76 378 72 388 62 402 74 412 70 426 60 438 74 450 71 464 64 480 72 496 84 494 98 484 94 480 104 474 92 462 94 456 92 446 108 440 92 428 93 418 96 414 110 406 94 392 92 382 102 374 94 364 96 356 96 352 84Z" fill={LEAF} />
                <Plant x={270} y={128} scale={0.9} />
                <Plant x={310} y={128} scale={0.7} />
            </g>

            {/* Thân nhà */}
            <rect x="120" y="150" width="400" height="650" fill={WALL} />
            <rect x="108" y="138" width="424" height="14" fill={MINT} />
            {ROOMS.map((room, index) => <Window key={index} room={room} index={index} />)}

            {/* Tầng trệt: cửa kính, mái hiên sọc */}
            <rect x="120" y="650" width="400" height="8" fill={LEAF} />
            <rect x="142" y="694" width="356" height="106" fill={LIGHT} />
            <path d="M142 694H300L250 800H142Z" fill={LIGHT_SOFT} opacity="0.6" />
            <Plant x={176} y={784} scale={1.15} />
            <Person x={424} y={728} hair="long" shirt={LEAF} />
            <rect x="372" y="768" width="104" height="32" fill={WOOD} />
            <rect x="364" y="764" width="120" height="7" fill={PAPER} />
            <path d="M226 800V694M320 800V694M273 800V694" stroke={WALL} strokeWidth="5" />
            <path d="M264 740V762M282 740V762" stroke={WALL} strokeWidth="3.500" strokeLinecap="round" />
            {Array.from({ length: 12 }, (_, i) => (
                <path key={i} d={`M${128 + i * 32} 672H${160 + i * 32}V698A16 12 0 0 1 ${128 + i * 32} 698Z`} fill={i % 2 ? LEAF : PAPER} />
            ))}

            <Tree x={584} />
            <Tree x={-70} scale={1.25} />
            <Tree x={730} scale={0.8} />
            <Scooter />
        </svg>
    );
}
