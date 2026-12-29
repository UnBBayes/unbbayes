import { moveInSight } from './inSight';

const box = (left: number, top: number, width: number, height: number) => ({ left, top, right: left + width, bottom: top + height });
const room = box(0, 0, 320, 300);
const top = box(100, 10, 120, 30);
const corner = box(170, 200, 140, 90);

describe('moveInSight (#3745)', () => {
  it.each([
    ['one in sight stays', box(20, 60, 100, 80), { x: 0, y: 0 }],
    ['one that is cut off moves just as far as it has to', box(-30, 250, 100, 80), { x: 30, y: -30 }],
    ['one that is far away too', box(900, 100, 100, 80), { x: -680, y: 0 }],
    ['one that is larger shows its top left corner', box(-50, 40, 400, 500), { x: 50, y: -40 }],
  ])('%s', (_, card, move) => {
    expect(moveInSight(card, room)).toEqual(move);
  });

  it.each([
    ['one under the view switch goes below it', box(110, -20, 100, 80), { x: 0, y: 60 }],
    ['one under the minimap takes the shorter way out, up', box(200, 130, 100, 80), { x: 0, y: -10 }],
    ['or to the left', box(80, 210, 100, 80), { x: -10, y: 0 }],
    ['one beside them stays', box(0, 0, 90, 80), { x: 0, y: 0 }],
    ['one that has no place shows its corner below the switch', box(0, 0, 300, 290), { x: 0, y: 40 }],
  ])('%s', (_, card, move) => {
    expect(moveInSight(card, room, { top, corner })).toEqual(move);
  });
});
