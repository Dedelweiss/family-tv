"""The family that lives at the foot of the clock. Loaded by render.py, whose helpers it uses."""
import math
import bpy
from mathutils import Matrix
from __main__ import CREAM, GOLD, INK, ONLY, OUT, PLAYERS, ball, box, frame, light_and_camera, mat, pipe, plinth, ring, solid, tube

SKIN = 'F3C6A0'
VIEW = (.2, -1, .24)
FLAPS = 8


def mirrored(make):
    for s in (-1, 1):
        make(s)


# ---------------------------------------------------------------- people
def body(top, trousers, shoes, skirt=False):
    t, p, s, k = mat(top, .75), mat(trousers, .7), mat(shoes, .4), mat(SKIN, .55)

    def side(d):
        ball(d * .105, -.04, .055, .09, s, (1, 1.45, .72))
        tube(d * .1, 0, .07, .062, .085, .36, k if skirt else p, .02, 24)
        pipe([(d * .15, 0, .77), (d * .27, -.02, .62), (d * .285, -.09, .47)], .058, t, [1.15, 1, .95])
        ball(d * .287, -.105, .43, .055, k)
    mirrored(side)
    if skirt:
        tube(0, 0, .27, .29, .15, .56, t, .04, 48)
    else:
        tube(0, 0, .37, .215, .165, .46, t, .06, 48)
        tube(0, 0, .33, .2, .205, .08, p, .02, 48)
    tube(0, 0, .8, .085, .08, .08, k, 0, 24)


def face(brow):
    k = mat(SKIN, .5)
    ball(0, 0, 1.07, .3, k, (1, .95, .97))
    ball(0, -.297, 1.035, .026, mat('E8AE88', .5))
    pipe([(-.075, -.27, .985), (-.04, -.285, .952), (0, -.29, .94), (.04, -.285, .952), (.075, -.27, .985)], .0125, mat('8A3A2E', .5))

    def side(d):
        ball(d * .108, -.268, 1.085, .036, mat(INK, .08), (.85, .5, 1.25))
        ball(d * .108 - .01, -.288, 1.103, .011, mat('FFFFFF', .1, 0, 1))
        ball(d * .18, -.232, 1.0, .046, mat('F09C88', .7), (1, .4, .65))
        pipe([(d * .065, -.284, 1.158), (d * .11, -.272, 1.172), (d * .152, -.252, 1.155)], .0115, mat(brow, .7))
        ball(d * .295, .01, 1.05, .055, k, (.55, 1, 1.1))
    mirrored(side)


def father(_):
    body('1E5F8C', '2B3440', '6B3F25')
    face('17171A')
    h = mat('17171C', .42)
    ball(0, .055, 1.145, .312, h, (1.02, 1, .92))
    for x, z, r in ((-.17, 1.345, .1), (-.05, 1.39, .115), (.08, 1.385, .11), (.19, 1.33, .09)):
        ball(x, -.13, z, r, h, (1.15, 1.1, .75), (0, .25, 0))
    mirrored(lambda d: ball(d * .275, .02, 1.14, .075, h, (.5, 1.1, 1.3)))
    solid([(-.075, .83), (.075, .83), (0, .74)], .03, mat(CREAM, .6), -.15, .005)


def mother(_):
    body('D8402A', '33474F', '3A2A24')
    face('C79A4C')
    h = mat('F2CD76', .45)
    ball(0, .06, 1.14, .322, h, (1.04, 1, .95))
    mirrored(lambda d: ball(d * .262, .02, 1.03, .13, h, (.62, 1.25, 1.35)))
    ball(0, .16, .98, .25, h, (1.12, .7, .9))
    for x, z, r, a in ((-.16, 1.29, .13, -.5), (.02, 1.335, .13, .1), (.17, 1.28, .125, .6)):
        ball(x, -.16, z, r, h, (1.25, .75, .68), (0, a, 0))
    ring(0, 0, .82, .115, .05, mat('FFE2A8', .8))


def daughter(_):
    body('7A5FE0', '7A5FE0', 'FFF4E0', skirt=True)
    face('C79A4C')
    h = mat('F6D684', .42)
    ball(0, .055, 1.145, .318, h, (1.03, 1, .94))
    ball(0, .17, .83, .27, h, (1.08, .55, 1.6))

    def side(d):
        pipe([(d * .2, -.1, 1.25), (d * .3, -.05, 1.05), (d * .275, -.07, .82), (d * .235, -.12, .6)], .078, h, [.8, 1.1, 1.05, .35])
        ball(d * .115, -.185, 1.295, .125, h, (1.2, .7, .72), (0, d * .5, 0))
    mirrored(side)
    mirrored(lambda d: ball(.21 + d * .05, -.2, 1.36 - d * .02, .055, mat('EF4A26', .4), (1.1, .6, .8), (0, d * .4, 0)))
    ball(.21, -.225, 1.36, .024, mat(GOLD, .3))


def son(_):
    body('3AA893', '4A4038', 'F4F1E8')
    face('4A2A18')
    h = mat('5E3620', .5)
    ball(0, .055, 1.145, .32, h, (1.04, 1, .95))
    ball(0, .13, .96, .27, h, (1.14, .72, .95))
    mirrored(lambda d: pipe([(d * .22, -.08, 1.24), (d * .305, -.03, 1.06), (d * .29, -.03, .88)], .075, h, [.9, 1.1, .5]))
    for x, z, r, a in ((-.19, 1.27, .11, -.75), (-.07, 1.32, .12, -.35), (.07, 1.325, .12, .3), (.19, 1.265, .105, .75)):
        ball(x, -.175, z, r, h, (1.15, .7, .75), (0, a, 0))
    ring(0, .03, .82, .13, .055, mat('2F8D7B', .8))
    mirrored(lambda d: pipe([(d * .04, -.17, .79), (d * .045, -.2, .66)], .011, mat(CREAM, .6)))


def glasses():
    m = mat('2B2B2F', .3)
    mirrored(lambda d: (ring(d * .108, -.292, 1.085, .072, .009, m, (math.pi / 2, 0, d * .12)), pipe([(d * .18, -.275, 1.09), (d * .29, -.05, 1.09)], .008, m)))
    pipe([(-.036, -.3, 1.09), (.036, -.3, 1.09)], .009, m)


def grandpa(_):
    body('6F7F4F', '5A4A3C', '3A2A24')
    face('E4E0D6')
    h = mat('F1EEE6', .6)
    mirrored(lambda d: (ball(d * .272, .05, 1.1, .1, h, (.6, 1.3, 1.25)), ball(d * .05, -.3, .99, .055, h, (1.35, .55, .62), (0, d * .35, 0))))
    ball(0, .16, 1.03, .245, h, (1.08, .72, .8))
    glasses()


def granny(_):
    body('D98BA6', '7A5A72', '5A3A4A', skirt=True)
    face('CFC9C0')
    h = mat('DAD8D6', .5)
    ball(0, .055, 1.145, .318, h, (1.03, 1, .94))
    ball(0, .1, 1.5, .13, h)
    mirrored(lambda d: ball(d * .12, -.18, 1.3, .13, h, (1.2, .7, .7), (0, d * .5, 0)))
    ring(0, -.02, .82, .13, .02, mat('FFF4E0', .2))
    glasses()


def baby(_):
    body('FFE08A', 'FFE08A', 'FFFFFF')
    face('B98A5A')
    ball(0, .05, 1.14, .312, mat('FFFFFF', .8), (1.02, 1, .93))
    ball(0, 0, 1.47, .065, mat('8CCBE0', .8))


# ---------------------------------------------------------------- cats, dog and rabbit
def cat_head(x, y, z, r, fur, light, eye, blaze=True):
    f, l = mat(fur, .6), mat(light, .65)
    ball(x, y, z, r, f, (1.08, .92, .92))
    ball(x, y - r * .68, z - r * .3, r * .46, l, (1.25, .75, .8))
    if blaze:
        ball(x, y - r * .72, z + r * .12, r * .26, l, (.55, .7, 1.6))
    ball(x, y - r * 1.04, z - r * .14, r * .09, mat('E88A86', .4), (1.2, .7, .8))

    def side(d):
        solid([(x + d * r * .28, z + r * .72), (x + d * r * .98, z + r * .4), (x + d * r * .86, z + r * 1.42)], r * .34, f, y, r * .06)
        solid([(x + d * r * .45, z + r * .72), (x + d * r * .86, z + r * .55), (x + d * r * .8, z + r * 1.16)], r * .06, mat('E7A79A', .7), y - r * .18, r * .02)
        ball(x + d * r * .42, y - r * .8, z + r * .12, r * .21, mat(eye, .08, 0, .5), (1, .5, 1.05))
        ball(x + d * r * .42, y - r * .89, z + r * .12, r * .13, mat(INK, .06), (.6, .5, 1.25))
        for k in (-1, 1):
            pipe([(x + d * r * .35, y - r * .95, z - r * .28), (x + d * r * 1.15, y - r * .85, z - r * (.26 - .13 * k))], r * .016, mat('FFFFFF', .5))
    mirrored(side)


def sitting_cat(fur, light, eye, stripes=None, blaze=True):
    f, l = mat(fur, .6), mat(light, .65)
    ball(0, .1, .27, .26, f, (.95, 1.05, 1.02))
    ball(0, 0, .43, .19, f, (.95, .9, 1.35))
    ball(0, -.105, .42, .12, l, (.95, .7, 1.5))
    mirrored(lambda d: (pipe([(d * .085, -.1, .4), (d * .09, -.16, .06)], .06, f, [1, .85]), ball(d * .09, -.2, .045, .065, l, (1, 1.3, .7)),
                        ball(d * .2, .02, .13, .13, f, (.7, 1.25, 1))))
    pipe([(.1, .3, .1), (.36, .2, .08), (.46, .0, .12), (.41, -.12, .24)], .055, f, [1, 1, 1, .8])
    ball(.408, -.125, .25, .05, l)
    cat_head(0, -.05, .8, .225, fur, light, eye, blaze)
    if stripes:
        s = mat(stripes, .6)
        for k in (-1, 0, 1):
            pipe([(k * .07, -.17, .985), (k * .06, -.05, 1.018)], .017, s)
        for a, b in (((.31, .2, .135), (.31, .25, .05)), ((.43, .07, .16), (.48, .1, .06))):
            pipe([a, b], .02, s)


def tuxedo(_):
    sitting_cat('1B1B20', 'FFFAF0', '9BD36A')


def tabby(_):
    sitting_cat('8A5A36', 'E8C9A0', 'F2B441', '4E2E1A', False)


def ginger(_):
    sitting_cat('DB8038', 'FFF0DC', '86BD5A', 'AE5A22', False)


def greycat(_):
    sitting_cat('79828C', 'E9ECEE', 'F2B441', '555D66', False)


def labrador(_):
    fur, light, dark = mat('DDB06A', .65), mat('F1D6A4', .7), mat('B98544', .65)
    ball(0, .2, .34, .25, fur, (.95, 1.3, 1.05))
    ball(0, -.02, .5, .2, fur, (1, .9, 1.4))
    ball(0, -.13, .47, .12, light, (1, .7, 1.4))
    mirrored(lambda d: (pipe([(d * .11, -.1, .45), (d * .12, -.17, .06)], .066, fur, [1.05, .9]), ball(d * .12, -.215, .05, .075, light, (1, 1.3, .7)), ball(d * .22, .1, .14, .14, fur, (.7, 1.25, 1))))
    pipe([(.05, .45, .2), (.3, .45, .14), (.44, .3, .22)], .055, fur, [1.1, 1, .5])
    ball(0, -.08, .93, .235, fur, (1.05, .95, .95))
    ball(0, -.275, .87, .135, light, (1.05, 1, .8))
    ball(0, -.405, .915, .05, mat(INK, .1), (1.25, .8, .85))
    ball(0, -.345, .79, .05, mat('EE7F86', .35), (.9, .6, 1.2))
    mirrored(lambda d: (ball(d * .245, -.05, .92, .13, dark, (.42, .85, 1.35), (0, d * .3, 0)), ball(d * .095, -.275, .985, .042, mat(INK, .05), (.9, .6, 1.1)), ball(d * .095 - .012, -.302, 1.0, .011, mat('FFFFFF', .1, 0, 1))))


def yorkie(_):
    """Gold head and feet, steel-blue coat that hangs, two pointed ears."""
    gold, pale, coat = mat('C98A45', .7), mat('E3B271', .75), mat('4C5663', .55)
    ball(0, .16, .33, .23, coat, (.95, 1.45, .95))
    for k in range(5):
        mirrored(lambda d: pipe([(d * .1, -.08 + k * .12, .5), (d * .225, -.09 + k * .125, .36), (d * .235, -.1 + k * .13, .13)], .058, coat, [.9, 1.1, .4]))
    mirrored(lambda d: (tube(d * .11, -.1, .02, .065, .06, .24, gold, .02, 24), ball(d * .11, -.14, .045, .07, gold, (1, 1.25, .7)), tube(d * .12, .4, .02, .06, .06, .2, gold, .02, 24)))
    ball(0, -.12, .42, .17, gold, (1, .7, 1.15))
    pipe([(0, .46, .42), (0, .56, .6), (.03, .52, .72)], .055, coat, [1, 1, .5])
    x, y, z, r = 0, -.17, .73, .215
    ball(x, y, z, r, gold, (1.05, .95, .95))
    ball(0, y - .17, z - .055, .115, pale, (1.1, .95, .85))
    ball(0, y - .278, z + .005, .042, mat(INK, .1), (1.2, .8, .85))
    ball(.012, y - .255, z - .125, .038, mat('EE7F86', .35), (.9, .6, 1.3))

    def side(d):
        solid([(d * .06, z + .15), (d * .235, z + .07), (d * .225, z + .4)], .08, gold, y, .015)
        solid([(d * .105, z + .17), (d * .205, z + .125), (d * .205, z + .325)], .02, mat('E9A996', .7), y - .045, .005)
        ball(d * .088, y - .185, z + .05, .042, mat(INK, .05), (.9, .6, 1))
        ball(d * .088 - .012, y - .213, z + .068, .011, mat('FFFFFF', .1, 0, 1))
        pipe([(d * .05, y - .18, z - .01), (d * .15, y - .19, z - .1), (d * .15, y - .15, z - .27)], .046, pale, [.8, 1.1, .35])
        pipe([(d * .17, y - .06, z + .06), (d * .235, y - .05, z - .08), (d * .2, y - .05, z - .26)], .055, gold, [.9, 1.1, .4])
    mirrored(side)
    for k in (-1, 0, 1):
        pipe([(k * .03, y - .08, z + .2), (k * .075, y - .185, z + .13)], .03, pale, [1, .5])


def wings(x, y, z, flap, size=1.0):
    """Two rows of feathers on each side; flap goes round from 0 to 1."""
    white, soft = mat('FFFFFF', .5, 0, .12), mat('E4EEF2', .6)
    lift = math.radians(24 + 34 * math.cos(2 * math.pi * flap))

    def side(d):
        for row, (count, long, m, back) in enumerate(((6, .62, white, .03), (5, .36, soft, -.02))):
            for k in range(count):
                a = lift - math.radians(17) * k * (.9 if row == 0 else .8)
                n = size * long * (1 - .1 * k)
                rx, rz = x + d * size * .05 * k * math.cos(lift), z + size * .035 * k * math.sin(lift) - .01 * k
                ball(rx + d * math.cos(a) * n / 2, y + back, rz + math.sin(a) * n / 2, n / 2, m, (1, .13, .26), (0, -a if d > 0 else math.pi + a, 0))
    mirrored(side)


def still_frame(w, low, high):
    """Unseen marks: every picture of the flight is framed the same way."""
    for x, z in ((-w, low), (w, low), (-w, high), (w, high)):
        o = ball(x, 0, z, .01, mat(INK))
        o.hide_render = True


def angel_cat(flap):
    f, l = mat('1B1B20', .6), mat('FFFAF0', .65)
    still_frame(.86, -.08, 1.35)
    wings(0, .2, .5, flap)
    ball(0, .16, .42, .2, f, (.95, 1.6, .95))
    ball(0, -.06, .37, .14, l, (.95, .9, 1))
    mirrored(lambda d: (pipe([(d * .1, -.08, .36), (d * .13, -.26, .28), (d * .12, -.4, .3)], .055, f, [1, .95, .8]), ball(d * .12, -.42, .3, .06, l),
                        pipe([(d * .11, .36, .34), (d * .15, .5, .17), (d * .14, .56, .06)], .055, f, [1, .95, .8]), ball(d * .14, .56, .04, .058, l)))
    pipe([(0, .46, .46), (.16, .6, .56), (.3, .6, .74), (.27, .6, .9)], .048, f, [1, 1, 1, .8])
    ball(.268, .6, .91, .046, l)
    cat_head(0, -.16, .66, .215, '1B1B20', 'FFFAF0', '9BD36A')


def angel_rabbit(flap):
    fur, l, pink = mat('D9C3A5', .7), mat('FFF8EA', .75), mat('EFA9A0', .7)
    still_frame(.86, -.08, 1.35)
    wings(0, .18, .46, (flap + .5) % 1, .9)
    ball(0, .14, .38, .215, fur, (.98, 1.3, .98))
    ball(0, -.05, .33, .15, l, (.95, .8, 1))
    ball(0, .44, .42, .085, l)
    mirrored(lambda d: (pipe([(d * .09, -.1, .32), (d * .1, -.25, .27)], .05, fur, [1, .85]), ball(d * .1, -.27, .265, .054, l),
                        ball(d * .15, .26, .17, .09, fur, (.75, 1.7, .65), (.5, 0, 0))))
    ball(0, -.14, .66, .2, fur, (1.02, .95, .97))
    ball(0, -.29, .6, .095, l, (1.2, .75, .85))
    ball(0, -.362, .635, .024, pink, (1.3, .8, .9))

    def side(d):
        ball(d * .1, -.08, 1.02, .2, fur, (.36, .28, 1.12), (0, d * .16, 0))
        ball(d * .103, -.128, 1.02, .16, pink, (.24, .1, 1.1), (0, d * .16, 0))
        ball(d * .098, -.305, .71, .036, mat(INK, .05), (.85, .6, 1.15))
        ball(d * .098 - .011, -.328, .725, .01, mat('FFFFFF', .1, 0, 1))
    mirrored(side)


# ---------------------------------------------------------------- four of a kind
def placed(make, x, y, turn, scale, *arg):
    """Builds at the origin, facing the camera, then puts everything there."""
    before = set(bpy.data.objects)
    make(*arg)
    bpy.context.view_layer.update()
    move = Matrix.Translation((x, y, 0)) @ Matrix.Rotation(turn, 4, 'Z') @ Matrix.Scale(scale, 4)
    for o in set(bpy.data.objects) - before:
        o.matrix_world = move @ o.matrix_world


def hen(feathers, wing, tail):
    f, red, beak = mat(feathers, .75), mat('D9331F', .45), mat('F2A73B', .4)
    ball(0, .06, .34, .24, f, (.92, 1.2, .95), (.25, 0, 0))
    ball(0, -.1, .47, .16, f, (.9, .9, 1.25), (.35, 0, 0))
    ball(0, -.2, .68, .125, f)
    mirrored(lambda d: (ball(d * .2, .08, .36, .16, mat(wing, .75), (.38, 1.25, .85), (.35, 0, 0)), ball(d * .1, -.27, .71, .022, mat(INK, .05)),
                        pipe([(d * .08, .04, .16), (d * .08, .02, .02)], .018, beak), pipe([(d * .08, .04, .015), (d * .09, -.09, .012)], .016, beak)))
    for a, h in ((-.5, .62), (0, .72), (.5, .62)):
        ball(a * .16, .36, h, .15, mat(tail, .75), (.38, .55, 1.25), (-.55, a * .5, 0))
    for y, z, r in ((-.27, .8, .042), (-.2, .83, .05), (-.13, .8, .042)):
        ball(0, y, z, r, red, (.5, 1, 1.15))
    tube(0, -.36, .655, .035, 0, .1, beak, 0, 12, (math.pi / 2, 0, 0))
    ball(0, -.31, .6, .034, red, (.8, .7, 1.4))


def hens(_):
    for x, y, turn, colors in ((-.43, .16, .45, ('FFFAF0', 'F1E6D2', 'FFFFFF')), (.13, .2, .05, ('B4562A', '9A4420', '6E2C17')),
                               (-.14, -.2, .3, ('1E1C24', '2B2935', '12333A')), (.42, -.16, -.5, ('9AA3A8', '7E888E', '666F75'))):
        placed(hen, x, y, turn, .66, *colors)


def turtle(shell, plate, skin):
    s, k = mat(shell, .4), mat(skin, .6)
    ball(0, .04, .17, .27, s, (.95, 1.15, .78))
    ring(0, .04, .15, .255, .035, mat('E8D39A', .5)).scale = (1, 1.16, 1)
    for x, y, r in ((0, .04, .095), (-.13, -.06, .07), (.13, -.06, .07), (-.13, .16, .07), (.13, .16, .07), (0, -.16, .06), (0, .25, .06)):
        z = .17 + .21 * math.sqrt(max(0, 1 - (x / .2565) ** 2 - ((y - .04) / .3105) ** 2))
        ball(x, y, z - .012, r, mat(plate, .35), (1, 1, .42))
    pipe([(0, -.2, .15), (0, -.36, .24)], .06, k)
    ball(0, -.4, .28, .1, k, (.95, 1.05, .95))
    mirrored(lambda d: (ball(d * .055, -.475, .315, .02, mat(INK, .05)), ball(d * .22, -.2, .06, .08, k, (.9, 1.2, .8)), ball(d * .22, .26, .055, .07, k, (.9, 1.2, .8))))
    tube(0, .38, .08, .035, 0, .1, k, 0, 12, (-math.pi / 2, 0, 0))


def turtles(_):
    for x, y, turn, colors in ((-.4, .2, .6, ('4E8D4A', '7DB65C', '9CC46A')), (.14, .26, .1, ('8A6A34', 'C9A052', 'A8B65E')),
                               (-.16, -.24, .3, ('2F7F78', '5DB5A4', '8CC7A0')), (.38, -.16, -.6, ('6A7D2E', 'A9BC4E', 'C2C776'))):
        placed(turtle, x, y, turn, .7, *colors)


# ---------------------------------------------------------------- pawns
MEMBERS = {'father': father, 'mother': mother, 'daughter': daughter, 'son': son, 'tuxedo': tuxedo, 'tabby': tabby, 'yorkie': yorkie,
           'grandpa': grandpa, 'granny': granny, 'baby': baby, 'ginger': ginger, 'greycat': greycat, 'labrador': labrador, 'hens': hens, 'turtles': turtles,
           'angelcat': lambda _: angel_cat(.12), 'angelrabbit': lambda _: angel_rabbit(.62)}


def pawn(job):
    """One of them on the round foot that carries the player's colour."""
    name, color = job
    MEMBERS[name](None)
    for o in [o for o in bpy.data.objects if o.hide_render]:
        bpy.data.objects.remove(o, do_unlink=True)
    flies = name.startswith('angel')
    for o in list(bpy.data.objects):
        o.location.z += .5 if flies else .14
        o.location.y -= .1 if name in ('tuxedo', 'tabby', 'yorkie', 'ginger', 'greycat', 'labrador') else 0
    if flies:
        tube(0, .12, .1, .03, .03, .62, mat(GOLD, .25, .9), 0, 16)
    plinth(mat(color))


# ---------------------------------------------------------------- all of them
def render_all(size=256):
    jobs = [(m.__name__, m, None) for m in (father, mother, daughter, son, grandpa, granny, baby, tuxedo, tabby, ginger, greycat, yorkie, labrador, hens, turtles)]
    jobs += [(f'{m.__name__}{k}', m, k / FLAPS) for m in (angel_cat, angel_rabbit) for k in range(FLAPS)]
    jobs += [(f'pawn/{n}{i}', pawn, (n, c)) for n in MEMBERS for i, c in enumerate(PLAYERS)]
    for name, build, arg in jobs:
        if ONLY and not any(name.startswith(o) for o in ONLY):
            continue
        for o in list(bpy.data.objects):
            bpy.data.objects.remove(o, do_unlink=True)
        build(arg)
        frame(light_and_camera(), VIEW)
        s = bpy.context.scene
        s.render.resolution_x = s.render.resolution_y = 192 if build is pawn else size
        s.render.filepath = f'{OUT}/{name}.png'
        bpy.ops.render.render(write_still=True)
