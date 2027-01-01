package com.zatsm1ka.launcheryou;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.HashMap;

/** Shapes and icons. Icons: Material Symbols Rounded, Google, Apache License 2.0, view box 0 -960 960 960. */
final class Art {
    static final String SEARCH = "M378-329q-108.16 0-183.08-75Q120-479 120-585t75-181q75-75 181.5-75t181 75Q632-691 632-584.85 632-542 618-502q-14 40-42 75l242 240q9 8.56 9 21.78T818-143q-9 9-22.22 9-13.22 0-21.78-9L533-384q-30 26-69.96 40.5Q423.08-329 378-329Zm-1-60q81.25 0 138.13-57.5Q572-504 572-585t-56.87-138.5Q458.25-781 377-781q-82.08 0-139.54 57.5Q180-666 180-585t57.46 138.5Q294.92-389 377-389Z";
    static final String BIG4 = "M200 -830h180q70 0 70 70v180q0 70 -70 70h-180q-70 0 -70 -70v-180q0 -70 70 -70ZM580 -830h180q70 0 70 70v180q0 70 -70 70h-180q-70 0 -70 -70v-180q0 -70 70 -70ZM200 -450h180q70 0 70 70v180q0 70 -70 70h-180q-70 0 -70 -70v-180q0 -70 70 -70ZM546 -450h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36ZM546 -270h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36ZM726 -450h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36ZM726 -270h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36Z";
    static final String BIG9 = "M180 -830h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM430 -830h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM680 -830h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM180 -580h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM430 -580h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM680 -580h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM180 -330h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM430 -330h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM680 -330h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50Z";
    static final String FIRST = "M480-790L760-510Q775-490 758-473Q740-456 720-472L510-682V-180Q510-150 480-150Q450-150 450-180V-682L240-472Q220-456 202-473Q185-490 200-510Z";
    static final String FOLDER = "M140-160q-24 0-42-18t-18-42v-520q0-24 18-42t42-18h281l60 60h339q24 0 42 18t18 42v460q0 24-18 42t-42 18H140Z";
    static final String LOCK = "M220-80q-24.75 0-42.37-17.63Q160-115.25 160-140v-434q0-24.75 17.63-42.38Q195.25-634 220-634h70v-96q0-78.85 55.61-134.42Q401.21-920 480.11-920q78.89 0 134.39 55.58Q670-808.85 670-730v96h70q24.75 0 42.38 17.62Q800-598.75 800-574v434q0 24.75-17.62 42.37Q764.75-80 740-80H220Zm130-554h260v-96q0-54.17-37.88-92.08-37.88-37.92-92-37.92T388-822.08q-38 37.91-38 92.08v96Z";
    static final String CLOSE = "M480-438 270-228q-9 9-21 9t-21-9q-9-9-9-21t9-21l210-210-210-210q-9-9-9-21t9-21q9-9 21-9t21 9l210 210 210-210q9-9 21-9t21 9q9 9 9 21t-9 21L522-480l210 210q9 9 9 21t-9 21q-9 9-21 9t-21-9L480-438Z";
    static final String WIDGETS = "M658-487 487-658q-5-5-7-10.13-2-5.14-2-11 0-5.87 2-10.87 2-5 7-10l171-171q5-5 10.13-7 5.14-2 11-2 5.87 0 10.87 2 5 2 10 7l171 171q5 5 7 10.13 2 5.14 2 11 0 5.87-2 10.87-2 5-7 10L700-487q-5 5-10.13 7-5.14 2-11 2-5.87 0-10.87-2-5-2-10-7Zm-538-81v-241q0-12.75 8.63-21.38Q137.25-839 150-839h241q12.75 0 21.38 8.62Q421-821.75 421-809v241q0 12.75-8.62 21.37Q403.75-538 391-538H150q-12.75 0-21.37-8.63Q120-555.25 120-568Zm418 418v-241q0-12.75 8.63-21.38Q555.25-421 568-421h241q12.75 0 21.38 8.62Q839-403.75 839-391v241q0 12.75-8.62 21.37Q821.75-120 809-120H568q-12.75 0-21.37-8.63Q538-137.25 538-150Zm-418 0v-241q0-12.75 8.63-21.38Q137.25-421 150-421h241q12.75 0 21.38 8.62Q421-403.75 421-391v241q0 12.75-8.62 21.37Q403.75-120 391-120H150q-12.75 0-21.37-8.63Q120-137.25 120-150Z";
    static final String WALL = "M180-120q-24 0-42-18t-18-42v-240q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v240h240q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H180Zm600 0H540q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h240v-240q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v240q0 24-18 42t-42 18ZM448-293l120-155q5-6 12-6t12 6l117 156q5 8 .75 16T697-268H268q-9 0-13.5-8t1.5-16l87-112q5-6 12-6t12 6l81 111ZM120-780q0-24 18-42t42-18h240q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H180v240q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63-8.5-8.62-8.5-21.37v-240Zm720 0v240q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63-8.5-8.62-8.5-21.37v-240H540q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h240q24 0 42 18t18 42ZM585.5-585.5Q570-601 570-624t15.5-38.5Q601-678 624-678t38.5 15.5Q678-647 678-624t-15.5 38.5Q647-570 624-570t-38.5-15.5Z";
    static final String TUNE = "M435.5-128.63Q427-137.25 427-150v-165q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v53h323q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H487v52q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63ZM150-202q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h187q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H150Zm165.5-174.63Q307-385.25 307-398v-52H150q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h157v-54q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v166q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63ZM457-450q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h353q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H457Zm144.5-173.63Q593-632.25 593-645v-165q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v52h157q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H653v53q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63ZM150-698q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h353q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H150Z";
    static final String REMOVE = "M310-453h340q12.75 0 21.38-8.68 8.62-8.67 8.62-21.5 0-12.82-8.62-21.32-8.63-8.5-21.38-8.5H310q-12.75 0-21.37 8.68-8.63 8.67-8.63 21.5 0 12.82 8.63 21.32 8.62 8.5 21.37 8.5ZM480.27-80q-82.74 0-155.5-31.5Q252-143 197.5-197.5t-86-127.34Q80-397.68 80-480.5t31.5-155.66Q143-709 197.5-763t127.34-85.5Q397.68-880 480.5-880t155.66 31.5Q709-817 763-763t85.5 127Q880-563 880-480.27q0 82.74-31.5 155.5Q817-252 763-197.68q-54 54.31-127 86Q563-80 480.27-80Z";
    static final String INFO = "M504.5-288.63q8.5-8.62 8.5-21.37v-180q0-12.75-8.68-21.38-8.67-8.62-21.5-8.62-12.82 0-21.32 8.62-8.5 8.63-8.5 21.38v180q0 12.75 8.68 21.37 8.67 8.63 21.5 8.63 12.82 0 21.32-8.63Zm-1-314.57q9.5-9.2 9.5-22.8 0-14.45-9.48-24.22-9.48-9.78-23.5-9.78t-23.52 9.78Q447-640.45 447-626q0 13.6 9.48 22.8 9.48 9.2 23.5 9.2t23.52-9.2ZM480.27-80q-82.74 0-155.5-31.5Q252-143 197.5-197.5t-86-127.34Q80-397.68 80-480.5t31.5-155.66Q143-709 197.5-763t127.34-85.5Q397.68-880 480.5-880t155.66 31.5Q709-817 763-763t85.5 127Q880-563 880-480.27q0 82.74-31.5 155.5Q817-252 763-197.68q-54 54.31-127 86Q563-80 480.27-80Z";
    static final String DELETE = "M261-120q-24.75 0-42.37-17.63Q201-155.25 201-180v-570h-11q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h158q0-13 8.63-21.5 8.62-8.5 21.37-8.5h204q12.75 0 21.38 8.62Q612-822.75 612-810h158q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5h-11v570q0 24.75-17.62 42.37Q723.75-120 699-120H261Zm157.5-154.63q8.5-8.62 8.5-21.37v-339q0-12.75-8.68-21.38-8.67-8.62-21.5-8.62-12.82 0-21.32 8.62-8.5 8.63-8.5 21.38v339q0 12.75 8.68 21.37 8.67 8.63 21.5 8.63 12.82 0 21.32-8.63Zm166 0q8.5-8.62 8.5-21.37v-339q0-12.75-8.68-21.38-8.67-8.62-21.5-8.62-12.82 0-21.32 8.62-8.5 8.63-8.5 21.38v339q0 12.75 8.68 21.37 8.67 8.63 21.5 8.63 12.82 0 21.32-8.63Z";
    static final String HOME = "M160-180v-390q0-14.25 6.38-27 6.37-12.75 17.62-21l260-195q15.68-12 35.84-12Q500-825 516-813l260 195q11.25 8.25 17.63 21 6.37 12.75 6.37 27v390q0 24.75-17.62 42.37Q764.75-120 740-120H590q-12.75 0-21.37-8.63Q560-137.25 560-150v-220q0-12.75-8.62-21.38Q542.75-400 530-400H430q-12.75 0-21.37 8.62Q400-382.75 400-370v220q0 12.75-8.62 21.37Q382.75-120 370-120H220q-24.75 0-42.37-17.63Q160-155.25 160-180Z";
    static final String RESIZE = "M450-198v-159q0-13 8.5-21.5T480-387q13 0 21.5 8.5T510-357v159l67-67q9-9 22-9t22 9q9 9 9 22t-9 22L501-101q-5 5-10 7t-11 2q-6 0-11-2t-10-7L339-221q-9-9-9-22t9-22q9-9 22-9t22 9l67 67ZM198-450l62 62q9 9 9 22t-9 22q-9 9-22 9t-22-9L101-459q-5-5-7-10t-2-11q0-6 2-11t7-10l116-116q9-9 22-9t22 9q9 9 9 22t-9 22l-63 63h159q13 0 21.5 8.5T387-480q0 13-8.5 21.5T357-450H198Zm564 0H604q-13 0-21.5-8.5T574-480q0-13 8.5-21.5T604-510h158l-62-62q-9-9-9-22t9-22q9-9 22-9t22 9l115 115q5 5 7 10t2 11q0 6-2 11t-7 10L744-344q-9 9-22 9t-22-9q-9-9-9-22t9-22l62-62ZM450-762l-62 62q-9 9-22 9t-22-9q-9-9-9-22t9-22l115-115q5-5 10-7t11-2q6 0 11 2t10 7l115 115q9 9 9 22t-9 22q-9 9-22 9t-22-9l-62-62v158q0 13-8.5 21.5T480-574q-13 0-21.5-8.5T450-604v-158Z";
    static final String GO = "M530-481 353-658q-9-9-8.5-21t9.5-21q9-9 21.5-9t21.5 9l198 198q5 5 7 10t2 11q0 6-2 11t-7 10L396-261q-9 9-21 8.5t-21-9.5q-9-9-9-21.5t9-21.5l176-176Z";
    static final String BOLT = "M420-360H260l300-520-40 320h180L380-80l40-280Z";
    static final String BACK = "m274-450 227 227q9 9 9 21t-9 21q-9 9-21 9t-21-9L181-459q-5-5-7-10t-2-11q0-6 2-11t7-10l278-278q9-9 21-9t21 9q9 9 9 21t-9 21L274-510h496q13 0 21.5 8.5T800-480q0 13-8.5 21.5T770-450H274Z";

    static final String TORCH = "M240-764v-56q0-24.75 17.63-42.38Q275.25-880 300-880h360q24.75 0 42.38 17.62Q720-844.75 720-820v56H240Zm276 423.18q15-14.83 15-36Q531-398 516.18-413q-14.83-15-36-15Q459-428 444-413.18q-15 14.83-15 36Q429-356 443.82-341q14.83 15 36 15Q501-326 516-340.82ZM330-140v-383l-80-117q-5.38-7.73-7.69-16.23Q240-664.73 240-674v-30h480v30q0 9.27-2.31 17.77T710-640l-80 117v383q0 24.75-17.62 42.37Q594.75-80 570-80H390q-24.75 0-42.37-17.63Q330-115.25 330-140Z";
    static final String WIFI = "M417-154q-27-27-27-63t27-63q27-27 63-27t63 27q27 27 27 63t-27 63q-27 27-63 27t-63-27Zm209-378.5Q694-505 757-451q14 12 15 30.5T759-388q-14 14-32 13t-33-13q-53-44-106.5-63T480-470q-54 0-107.5 19T266-388q-15 12-33 13t-32-13q-14-14-13-32.5t15-30.5q63-54 131-81.5T480-560q78 0 146 27.5Zm95.5-219Q835-703 926-622q14 13 15.5 31.5T929-558q-14 14-33.5 13.5T861-558q-83-70-178-111t-203-41q-108 0-203 41T99-558q-15 13-34 13.5T32-558q-14-14-13-32.5T34-622q91-81 204.5-129.5T480-800q128 0 241.5 48.5Z";
    static final String BLUE = "M450-136v-272L277-235q-9 9-21 9t-21-9q-9-9-9-21t9-21l203-203-203-203q-9-9-9-21t9-21q9-9 21-9t21 9l173 173v-272q0-14 9.5-22t20.5-8q5 0 10.5 2t10.5 7l172 172q5 5 7 10t2 11q0 6-2 11t-7 10L522-480l151 151q5 5 7 10t2 11q0 6-2 11t-7 10L501-115q-5 5-10.5 7t-10.5 2q-11 0-20.5-8t-9.5-22Zm60-416 100-100-100-98v198Zm0 342 100-98-100-100v198Z";
    static final String VOLUME = "M780-481q0-94-52.5-169T590-759q-12-5-17-16t0-22q5-12 17.5-16.5t25.5.5q101 41 162.5 131T840-481q0 111-61.5 201T616-149q-13 5-25.5.5T573-165q-5-11 0-22t17-16q85-34 137.5-109T780-481ZM280-360H150q-13 0-21.5-8.5T120-390v-180q0-13 8.5-21.5T150-600h130l149-149q14-14 32.5-6.5T480-728v496q0 20-18.5 27.5T429-211L280-360Zm380-120q0 52-26 94t-73 64q-8 4-14.5-1t-6.5-13v-289q0-8 6.5-13t14.5-1q47 22 73 65t26 94Z";
    static final String CAMERA = "M480-267q72 0 121-49t49-121q0-73-49-121.5T480-607q-73 0-121.5 48.5T310-437q0 72 48.5 121T480-267Zm0-60q-48 0-79-31.5T370-437q0-48 31-79t79-31q47 0 78.5 31t31.5 79q0 47-31.5 78.5T480-327ZM140-120q-24 0-42-18t-18-42v-513q0-23 18-41.5t42-18.5h147l55-66q8-11 20-16t26-5h184q14 0 26 5t20 16l55 66h147q23 0 41.5 18.5T880-693v513q0 24-18.5 42T820-120H140Z";
    static final String ALARM = "M512-450v-160q0-13-8.5-21.5T482-640q-13 0-21.5 8.5T452-610v172q0 6 2 11t7 10l118 118q9 9 21 9t21-9q9-9 9-21t-9-21L512-450ZM339.5-110q-65.5-28-114-77t-77-114Q120-366 120-441q0-74 28.5-139.5t77-114.5q48.5-49 114-77T479-800q74 0 139.5 28T733-695q49 49 77 114.5T838-441q0 75-28 140t-77 114q-49 49-114.5 77T479-82q-74 0-139.5-28ZM71-688q-9-9-8.5-21t9.5-21l121-117q9-8 21.5-7.5T235-846q9 9 8.5 21t-9.5 21L113-687q-9 8-21.5 7.5T71-688Zm816 0q-8 8-20.5 8.5T845-687L724-804q-9-8-9.5-20.5T723-846q8-8 20.5-8.5T765-847l121 117q9 8 9.5 20.5T887-688Z";
    static final String SHOT = "M720-360H620q-8 0-14 6t-6 14q0 8 6 14t14 6h110q13 0 21.5-8.5T760-350v-110q0-8-6-14t-14-6q-8 0-14 6t-6 14v100ZM240-680h100q8 0 14-6t6-14q0-8-6-14t-14-6H230q-13 0-21.5 8.5T200-690v110q0 8 6 14t14 6q8 0 14-6t6-14v-100ZM140-200q-24 0-42-18t-18-42v-520q0-24 18-42t42-18h680q24 0 42 18t18 42v520q0 24-18 42t-42 18H630v50q0 13-8.5 21.5T600-120H360q-13 0-21.5-8.5T330-150v-50H140Z";
    static final String TILES = "m289-572 167-267q5-7 11-10.5t14-3.5q8 0 14 3.5t11 10.5l167 267q5 8 4.5 16t-4.5 15q-4 7-10.6 11t-15.4 4H315q-8.8 0-15.4-4T289-541q-4-7-4.5-15t4.5-16ZM706-80q-72.5 0-123.25-50.75T532-254q0-72.5 50.75-123.25T706-428q72.5 0 123.25 50.75T880-254q0 72.5-50.75 123.25T706-80Zm-586-55v-244q0-12.75 8.63-21.38Q137.25-409 150-409h244q12.75 0 21.38 8.62Q424-391.75 424-379v244q0 12.75-8.62 21.37Q406.75-105 394-105H150q-12.75 0-21.37-8.63Q120-122.25 120-135Z";
    static final String SHARE = "M686-80q-47.5 0-80.75-33.25T572-194q0-8 5-34L278-403q-16.28 17.34-37.64 27.17Q219-366 194-366q-47.5 0-80.75-33T80-480q0-48 33.25-81T194-594q24 0 45 9.3 21 9.29 37 25.7l301-173q-2-8-3.5-16.5T572-766q0-47.5 33.25-80.75T686-880q47.5 0 80.75 33.25T800-766q0 47.5-33.25 80.75T686-652q-23.27 0-43.64-9Q622-670 606-685L302-516q3 8 4.5 17.5t1.5 18q0 8.5-1 16t-3 15.5l303 173q16-15 36.09-23.5 20.1-8.5 43.07-8.5Q734-308 767-274.75T800-194q0 47.5-33.25 80.75T686-80Z";
    static final String HIDE = "M794-86 648-229q-41 15-83 22t-85 7q-136 0-247-75.5T56-471q-4-7-5.5-14T49-500q0-8 1.5-15t5.5-14q26-46 56-89t70-78L77-801q-9-9-9-21t9-21q9-9 21.5-9t21.5 9l716 716q8 8 8 19.5T836-87q-8 10-20.5 10T794-86ZM480-330q14 0 28.5-2t28.5-8L320-557q-5 14-7.5 28.5T310-500q0 71 49.5 120.5T480-330Zm5-470q135 0 245.5 76T905-528q4 7 5.5 13.5T912-500q0 8-1.5 14.5T905-472q-24 45-53.5 86.5T784-311q-11 10-25 9t-25-12l-93-93q-5-5-6-12.5t2-14.5q7-16 10-32.5t3-33.5q0-71-49.5-120.5T480-670q-17 0-33.5 3T414-657q-7 3-14.5 2t-12.5-6l-59-60q-14-14-10-33.5t23-25.5q35-11 71.5-15.5T485-800Zm72 219q20 20 28.5 46.5T589-480q-1 5-6 7.5t-10-2.5L455-593q-4-4-2.5-9.5t6.5-7.5q26-5 52 2.5t46 26.5Z";
    static final String PLAY = "M320-258v-450q0-14 9-22t21-8q4 0 8 1t8 3l354 226q7 5 10.5 11t3.5 14q0 8-3.5 14T720-458L366-232q-4 2-8 3t-8 1q-12 0-21-8t-9-22Z";
    static final String PAUSE = "M615-200q-24.75 0-42.37-17.63Q555-235.25 555-260v-440q0-24.75 17.63-42.38Q590.25-760 615-760h55q24.75 0 42.38 17.62Q730-724.75 730-700v440q0 24.75-17.62 42.37Q694.75-200 670-200h-55Zm-325 0q-24.75 0-42.37-17.63Q230-235.25 230-260v-440q0-24.75 17.63-42.38Q265.25-760 290-760h55q24.75 0 42.38 17.62Q405-724.75 405-700v440q0 24.75-17.62 42.37Q369.75-200 345-200h-55Z";
    static final String NEXT = "M680-270v-420q0-13 8.5-21.5T710-720q13 0 21.5 8.5T740-690v420q0 13-8.5 21.5T710-240q-13 0-21.5-8.5T680-270Zm-460-27v-366q0-14 9-22t21-8q5 0 9 1.5t8 4.5l263 182q7 5 10 11.5t3 13.5q0 7-3 13.5T530-455L267-273q-4 3-8 4.5t-9 1.5q-12 0-21-8t-9-22Z";
    static final String PREV = "M220-270v-420q0-13 8.5-21.5T250-720q13 0 21.5 8.5T280-690v420q0 13-8.5 21.5T250-240q-13 0-21.5-8.5T220-270Zm473-3L430-455q-7-5-10-11.5t-3-13.5q0-7 3-13.5t10-11.5l263-182q4-3 8-4.5t9-1.5q12 0 21 8t9 22v366q0 14-9 22t-21 8q-5 0-9-1.5t-8-4.5Z";
    static final String NOTE = "M286.5-163.5Q243-207 243-270t43.5-106.5Q330-420 393-420q28 0 50.5 8t39.5 22v-420q0-13 8.5-21.5T513-840h174q13 0 21.5 8.5T717-810v75q0 13-8.5 21.5T687-705H543v435q0 63-43.5 106.5T393-120q-63 0-106.5-43.5Z";
    static final String CLOUD = "M220-477q0 64 27.5 117.5T337-266v-94q0-13 8.5-21.5T367-390q13 0 21.5 8.5T397-360v170q0 13-8.5 21.5T367-160H197q-13 0-21.5-8.5T167-190q0-13 8.5-21.5T197-220h100q-64-48-100.5-108.5T160-477q0-89 46.5-167.5T340-765q11-5 21.5 0t15.5 16q4 11 0 22t-15 16q-62 32-102 94.5T220-477Zm380 317q-50 0-85-35t-35-85q0-48 33-83t81-37q17-36 50.5-58t75.5-22q53 0 91.5 34.5T858-360h2q42 0 71 30t29 69q0 42-29 71.5T860-160H600Zm26-534v94q0 13-8.5 21.5T596-570q-13 0-21.5-8.5T566-600v-170q0-13 8.5-21.5T596-800h170q13 0 21.5 8.5T796-770q0 13-8.5 21.5T766-740H665q41 34 74 80.5t49 97.5q4 12-2.5 23T766-526q-12 2-23-5t-15-19q-14-42-39-77t-63-67Z";
    static final String IMAGE = "M180-120q-24 0-42-18t-18-42v-600q0-24 18-42t42-18h600q24 0 42 18t18 42v600q0 24-18 42t-42 18H180Zm86-157h429q9 0 13-8t-1-16L590-457q-5-6-12-6t-12 6L446-302l-81-111q-5-6-12-6t-12 6l-86 112q-6 8-2 16t13 8Z";

    private static final HashMap<String, Path> PATHS = new HashMap<>();

    private Art() {}

    static int fade(int color, int alpha) { return color & 0xFFFFFF | ((color >>> 24) * alpha / 255) << 24; }

    static void icon(Canvas c, Paint paint, String data, float x, float y, float size, int color) {
        Path q = PATHS.get(data);
        if (q == null) PATHS.put(data, q = parse(data));
        c.save();
        c.translate(x, y);
        c.scale(size / 960, size / 960);
        c.translate(0, 960);
        paint.setColor(color);
        c.drawPath(q, paint);
        c.restore();
    }

    /** Plates of icons. NONE has no plate; where one is still needed it is a squircle. */
    static final int CIRCLE = 0, SQUARE = 1, COOKIE = 2, SQUIRCLE = 3, DROP = 4, CLOVER = 5, FLOWER = 6, HEXAGON = 7, DIAMOND = 8, ARCH = 9, LEAF = 10, NONE = 11, SHAPES = 12;

    private static final java.util.concurrent.ConcurrentHashMap<String, Path> PLATES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Made once for every size; nobody changes it afterwards. */
    static Path plate(int shape, float size) {
        String key = key(shape) + " " + size;
        Path q = PLATES.get(key);
        if (q != null) return q;
        // a slider in the settings asks for many sizes
        if (PLATES.size() > 60) PLATES.clear();
        PLATES.put(key, q = shape < SHAPES ? make(shape, size) : own(one(shape), size));
        return q;
    }

    /** What makes the user's own plate: petals, their depth, from a diamond over a circle to a square, turned by degrees, and the largest circle inside in thousandths. */
    private static volatile int[][] own = {};
    private static volatile String ownText = "";
    static final int OWN = 8;

    /** "6.20.50.0_0.0.90.45": four numbers for each. Broken ones from a file are left out. */
    static int[][] own(String s) {
        if (s.equals(ownText)) return own;
        int[][] now = read(s);
        own = now;
        ownText = s;
        return now;
    }

    static int[][] read(String s) {
        java.util.List<int[]> all = new java.util.ArrayList<>();
        for (String one : s.split("_")) {
            if (!one.matches("[0-9]{1,2}\\.[0-9]{1,2}\\.[0-9]{1,3}\\.[0-9]{1,3}") || all.size() == OWN) continue;
            String[] f = one.split("\\.");
            int[] v = {Math.min(16, Integer.parseInt(f[0])), Math.min(45, Integer.parseInt(f[1])), Math.min(100, Integer.parseInt(f[2])), Integer.parseInt(f[3]) % 360, 0};
            if (v[0] < 2) v[0] = 0;
            v[4] = Math.round(1000 * least(v));
            all.add(v);
        }
        return all.toArray(new int[0][]);
    }

    static String write(java.util.List<int[]> all) {
        StringBuilder b = new StringBuilder();
        for (int[] v : all) b.append(b.length() == 0 ? "" : "_").append(v[0]).append('.').append(v[1]).append('.').append(v[2]).append('.').append(v[3]);
        return b.toString();
    }

    private static int[] one(int shape) {
        int[][] all = own;
        return shape - SHAPES < all.length ? all[shape - SHAPES] : new int[]{0, 0, 50, 0, 500};
    }

    /** The same text means the same plate. */
    static String key(int shape) {
        if (shape < SHAPES) return String.valueOf(shape);
        int[] v = one(shape);
        return "o" + v[0] + "." + v[1] + "." + v[2] + "." + v[3];
    }

    private static final int POINTS = 240;

    /** The outline, one unit wide, with its middle in the zero point. */
    private static float[] line(int[] o) {
        double p = o[2] <= 50 ? 1 + o[2] / 50.0 : 2 * Math.pow(7, (o[2] - 50) / 50.0), k = o[1] / 100.0, turn = Math.toRadians(o[3]);
        float[] xy = new float[2 * POINTS];
        float l = 9, t = 9, r = -9, b = -9;
        for (int i = 0; i < POINTS; i++) {
            double a = 2 * Math.PI * i / POINTS, d = Math.pow(Math.pow(Math.abs(Math.cos(a)), p) + Math.pow(Math.abs(Math.sin(a)), p), -1 / p);
            // the first petal looks up
            if (o[0] > 0) d *= (1 + k * Math.cos(o[0] * (a + Math.PI / 2))) / (1 + k);
            float x = (float) (d * Math.cos(a + turn)), y = (float) (d * Math.sin(a + turn));
            xy[2 * i] = x;
            xy[2 * i + 1] = y;
            l = Math.min(l, x);
            r = Math.max(r, x);
            t = Math.min(t, y);
            b = Math.max(b, y);
        }
        float s = 1 / Math.max(r - l, b - t);
        for (int i = 0; i < POINTS; i++) {
            xy[2 * i] = (xy[2 * i] - (l + r) / 2) * s;
            xy[2 * i + 1] = (xy[2 * i + 1] - (t + b) / 2) * s;
        }
        return xy;
    }

    private static float least(int[] o) {
        float[] xy = line(o);
        double d = 1;
        for (int i = 0; i < POINTS; i++) d = Math.min(d, Math.hypot(xy[2 * i], xy[2 * i + 1]));
        return (float) Math.min(.49, d - .01);
    }

    static Path own(int[] o, float size) {
        float[] xy = line(o);
        Path q = new Path();
        for (int i = 0; i < POINTS; i++) {
            float x = size * (xy[2 * i] + .5f), y = size * (xy[2 * i + 1] + .5f);
            if (i == 0) q.moveTo(x, y);
            else q.lineTo(x, y);
        }
        q.close();
        return q;
    }

    /** Degrees after which a turned plate looks the same again; 0 for those where turning makes no sense. */
    static int turns(int shape) {
        if (shape >= SHAPES) {
            int[] o = one(shape);
            boolean petals = o[0] > 0 && o[1] > 0;
            if (o[2] == 50) return petals ? 360 / o[0] : 0;
            return !petals || o[0] % 4 == 0 ? 90 : 360;
        }
        switch (shape) {
            case CIRCLE: case NONE: return 0;
            case COOKIE: return 40;
            case FLOWER: case HEXAGON: return 60;
            case LEAF: return 180;
            case DROP: case ARCH: return 360;
            default: return 90;
        }
    }

    /** The largest circle that stays inside of the plate however it is turned, as a part of its side. */
    static float inner(int shape) { return shape >= SHAPES ? one(shape)[4] / 1000f : shape == FLOWER || shape == CLOVER ? .392f : shape == DIAMOND ? .41f : shape == COOKIE ? .43f : shape == HEXAGON ? .46f : .49f; }

    /** Four corners can hold small icons. */
    static int roomy(int shape) { return shape >= SHAPES && one(shape)[4] < 455 || shape == COOKIE || shape == FLOWER || shape == DIAMOND || shape == NONE ? SQUARE : shape; }

    private static Path corners(float size, float a, float b, float c, float d) {
        Path q = new Path();
        a *= size; b *= size; c *= size; d *= size;
        q.addRoundRect(0, 0, size, size, new float[]{a, a, b, b, c, c, d, d}, Path.Direction.CW);
        return q;
    }

    /** A regular figure that stands on a corner, with soft corners, as large as the plate. */
    private static Path corner(int n, float size, float soft) {
        Path q = new Path();
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n, b = a - 2 * Math.PI / n, c = a + 2 * Math.PI / n;
            float x = (float) Math.sin(a), y = (float) -Math.cos(a);
            float x1 = x + ((float) Math.sin(b) - x) * soft, y1 = y + ((float) -Math.cos(b) - y) * soft;
            float x2 = x + ((float) Math.sin(c) - x) * soft, y2 = y + ((float) -Math.cos(c) - y) * soft;
            if (i == 0) q.moveTo(x1, y1);
            else q.lineTo(x1, y1);
            q.quadTo(x, y, x2, y2);
        }
        q.close();
        // the soft line ends a little before the corner: grown, so that it reaches the edge
        double s = Math.sin(Math.PI / n);
        float k = (float) (size / 2 / (1 - soft * s * s));
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(k, k);
        m.postTranslate(size / 2, size / 2);
        q.transform(m);
        return q;
    }

    private static Path make(int shape, float size) {
        float r = size / 2;
        switch (shape) {
            case SQUIRCLE:
            case NONE: {
                Path s = new Path();
                float k = size * .106f;
                s.moveTo(r, 0);
                s.cubicTo(size - k, 0, size, k, size, r);
                s.cubicTo(size, size - k, size - k, size, r, size);
                s.cubicTo(k, size, 0, size - k, 0, r);
                s.cubicTo(0, k, k, 0, r, 0);
                s.close();
                return s;
            }
            case DROP: return corners(size, .5f, .16f, .5f, .5f);
            case ARCH: return corners(size, .5f, .5f, .16f, .16f);
            case LEAF: return corners(size, .13f, .46f, .13f, .46f);
            case HEXAGON: return corner(6, size, .26f);
            case DIAMOND: return corner(4, size, .32f);
            case CLOVER: {
                Path s = new Path();
                for (int i = 0; i < 4; i++) s.addCircle(r + (i % 2 == 0 ? -.43f : .43f) * r, r + (i < 2 ? -.43f : .43f) * r, .57f * r, Path.Direction.CW);
                s.addCircle(r, r, .4f * r, Path.Direction.CW);
                return s;
            }
            case FLOWER: {
                Path s = new Path();
                for (int i = 0; i < 6; i++) s.addCircle(r + .59f * r * (float) Math.sin(i * Math.PI / 3), r - .59f * r * (float) Math.cos(i * Math.PI / 3), .41f * r, Path.Direction.CW);
                s.addCircle(r, r, .62f * r, Path.Direction.CW);
                return s;
            }
        }
        if (shape == 2) return cookiePath(r, r, r, 9, .07f, 0);
        Path q = new Path();
        if (shape == 1) q.addRoundRect(0, 0, size, size, size * .28f, size * .28f, Path.Direction.CW);
        else q.addCircle(r, r, r, Path.Direction.CW);
        return q;
    }

    static Path cookiePath(float x, float y, float r, int n, float k, float turn) {
        Path q = new Path();
        for (int i = 0; i < 240; i++) {
            double a = i / 240.0 * 2 * Math.PI, l = r * (1 + k * Math.cos(n * a)) / (1 + k);
            float px = (float) (x + l * Math.cos(a + turn)), py = (float) (y + l * Math.sin(a + turn));
            if (i == 0) q.moveTo(px, py);
            else q.lineTo(px, py);
        }
        q.close();
        return q;
    }

    /** SVG path data without arcs, which is all the icon set needs. */
    static Path parse(String s) {
        Path q = new Path();
        int i = 0, n = s.length();
        char cmd = 0;
        float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
        char last = 0;
        float[] a = new float[6];
        while (true) {
            while (i < n && (s.charAt(i) == ' ' || s.charAt(i) == ',')) i++;
            if (i >= n) return q;
            if (Character.isLetter(s.charAt(i))) cmd = s.charAt(i++);
            char u = Character.toUpperCase(cmd);
            boolean rel = u != cmd;
            if (u == 'Z') {
                q.close();
                x = sx;
                y = sy;
                last = u;
                continue;
            }
            int need = u == 'H' || u == 'V' ? 1 : u == 'C' ? 6 : u == 'S' || u == 'Q' ? 4 : 2;
            for (int k = 0; k < need; k++) {
                while (s.charAt(i) == ' ' || s.charAt(i) == ',') i++;
                int from = i;
                if (s.charAt(i) == '-') i++;
                boolean dot = false;
                while (i < n && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' && !dot)) dot |= s.charAt(i++) == '.';
                a[k] = Float.parseFloat(s.substring(from, i));
                if (rel) a[k] += u == 'V' || u != 'H' && k % 2 == 1 ? y : x;
            }
            float ox = x, oy = y;
            x = u == 'V' ? x : a[u == 'H' ? 0 : need - 2];
            y = u == 'H' ? y : a[need - 1];
            switch (u) {
                case 'M': q.moveTo(x, y); sx = x; sy = y; cmd = rel ? 'l' : 'L'; break;
                case 'Q': cx = a[0]; cy = a[1]; q.quadTo(cx, cy, x, y); break;
                case 'T':
                    cx = last == 'Q' || last == 'T' ? 2 * ox - cx : ox;
                    cy = last == 'Q' || last == 'T' ? 2 * oy - cy : oy;
                    q.quadTo(cx, cy, x, y);
                    break;
                case 'C': cx = a[2]; cy = a[3]; q.cubicTo(a[0], a[1], cx, cy, x, y); break;
                case 'S': {
                    boolean smooth = last == 'C' || last == 'S';
                    float bx = smooth ? 2 * ox - cx : ox, by = smooth ? 2 * oy - cy : oy;
                    cx = a[0];
                    cy = a[1];
                    q.cubicTo(bx, by, cx, cy, x, y);
                    break;
                }
                default: q.lineTo(x, y);
            }
            last = u;
        }
    }
}
