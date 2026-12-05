"""agent/lang/venue.json（日本語）を出力。司令塔が ja_jp / en_us にマージする。"""
import json, os
from lib import ROOT, mk

ITEMS = {'auto_door': '自動ドア', 'hot_snack_case': 'ホットスナックケース', 'drink_bar': 'ドリンクバー', 'call_button': '呼び出しボタン',
         'noise_meter': '静かに！メーター', 'vault_box': '跳び箱', 'gym_mat': '体育マット', 'train_rail_marker': '電車の走路マーカー',
         'ticket_gate': '改札', 'fountain_core': '噴水の中心', 'ufo_catcher': 'UFOキャッチャー', 'punching_machine': 'パンチングマシン',
         'medal_pusher': 'メダルプッシャー', 'movie_seat': '映画館の座席', 'movie_screen': '映画館のスクリーン枠'}
FLAT = {'medal': 'メダル', 'karaage': 'からあげ', 'nikuman': '肉まん', 'drink_cup': 'ドリンクバーのジュース', 'mystery_drink': '謎ドリンク'}
SUB = {'door_chime': '入店音が鳴る', 'ding_dong': 'ピンポーン', 'shh': '司書が「シーッ」と言う', 'train_melody': '発車メロディが流れる',
       'train_door': '電車のドアが動く', 'train_rumble': '電車が近づく', 'gate_beep': '改札がピッと鳴る', 'gate_slam': '改札がバタンと閉まる',
       'buzzer': '警告ブザーが鳴る', 'punch': 'ドン！', 'medals': 'メダルがジャラジャラ', 'coin': 'チャリン', 'fountain': '噴水が噴き上がる',
       'pour': '飲み物を注ぐ', 'crane': 'クレーンが動く', 'boing': 'ぼよーん', 'thud': 'ドスン'}


def main():
    j = {}
    for k, v in ITEMS.items():
        j['block.meiwaku.' + k] = v
        j['item.meiwaku.' + k] = v
    for k, v in FLAT.items():
        j['item.meiwaku.' + k] = v
    j['entity.meiwaku.train'] = '電車'
    for k, v in SUB.items():
        j['meiwaku.venue.sub.' + k] = v
    with open(mk(os.path.join(ROOT, 'agent', 'lang', 'venue.json')), 'w', encoding='utf-8') as f:
        json.dump(j, f, ensure_ascii=False, indent='\t')
    print('lang', len(j))


if __name__ == '__main__':
    main()
