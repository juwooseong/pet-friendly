// 두 서버(백엔드·프런트)가 뜬 뒤 실행된다. 백엔드가 Flyway로 스키마를 만든 상태에서
// E2E DB의 데이터를 비우고 테스트 장소를 넣는다 (TSK-QA-002). 실행할 때마다 같은 상태에서 시작한다.
import { E2E_DB, psql } from './db.mjs';
import { SEED_AREA_PLACE, SEED_HOSPITAL, SEED_PLACE, SEED_RECOMMEND_PLACES, SEED_REPORT_PLACE, SEED_STALE_PLACE } from './seed';

const DATA_TABLES = ['place_confirmations', 'place_reports', 'reviews', 'favorites', 'pets', 'places', 'users'];

export default function globalSetup() {
  const p = SEED_PLACE;
  const h = SEED_HOSPITAL;
  const r = SEED_REPORT_PLACE;
  const st = SEED_STALE_PLACE;
  const a = SEED_AREA_PLACE;
  const recommendRows = SEED_RECOMMEND_PLACES.map(
    (x) => `('${x.id}', '${x.name}', '${x.category}', '${x.categoryName}', '부산광역시 연제구',
             ST_SetSRID(ST_MakePoint(${x.longitude}, ${x.latitude}), 4326), ${x.latitude}, ${x.longitude},
             0.0, 0, ${x.allowedSizes ? `'${x.allowedSizes}'` : 'NULL'})`
  ).join(',\n');
  psql(
    E2E_DB,
    `
    TRUNCATE ${DATA_TABLES.join(', ')} CASCADE;
    INSERT INTO places (id, name, category, category_name, address, location, latitude, longitude,
                        rating, review_count, allowed_sizes, is_indoor_allowed, is_outdoor_allowed, has_off_leash_zone)
    VALUES ('${p.id}', '${p.name}', '${p.category}', '${p.categoryName}', '${p.address}',
            ST_SetSRID(ST_MakePoint(${p.longitude}, ${p.latitude}), 4326), ${p.latitude}, ${p.longitude},
            0.0, 0, '["SMALL", "MEDIUM"]', NULL, NULL, NULL);
    INSERT INTO places (id, public_data_id, data_source, name, category, category_name, address, location, latitude, longitude,
                        phone, operating_hours, rating, review_count, detail_synced_at, pet_policy_synced_at)
    VALUES ('${h.id}', '${h.publicDataId}', 'MOIS', '${h.name}', '${h.category}', '${h.categoryName}', '${h.address}',
            ST_SetSRID(ST_MakePoint(${h.longitude}, ${h.latitude}), 4326), ${h.latitude}, ${h.longitude},
            '${h.phone}', E'${h.operatingHours}', 0.0, 0, now(), now());
    INSERT INTO places (id, name, category, category_name, address, location, latitude, longitude,
                        rating, review_count, allowed_sizes, is_indoor_allowed, is_outdoor_allowed, has_off_leash_zone)
    VALUES ('${r.id}', '${r.name}', '${r.category}', '${r.categoryName}', '${r.address}',
            ST_SetSRID(ST_MakePoint(${r.longitude}, ${r.latitude}), 4326), ${r.latitude}, ${r.longitude},
            0.0, 0, '["SMALL"]', NULL, NULL, NULL);
    INSERT INTO places (id, name, category, category_name, address, location, latitude, longitude,
                        rating, review_count, allowed_sizes, public_data_modified_at)
    VALUES ('${st.id}', '${st.name}', '${st.category}', '${st.categoryName}', '${st.address}',
            ST_SetSRID(ST_MakePoint(${st.longitude}, ${st.latitude}), 4326), ${st.latitude}, ${st.longitude},
            0.0, 0, '["SMALL"]', TIMESTAMPTZ '${st.officialDate} 00:00:00+09');
    INSERT INTO places (id, name, category, category_name, address, location, latitude, longitude,
                        rating, review_count, allowed_sizes)
    VALUES ${recommendRows};
    INSERT INTO places (id, name, category, category_name, address, location, latitude, longitude,
                        rating, review_count, allowed_sizes, is_indoor_allowed)
    VALUES ('${a.id}', '${a.name}', '${a.category}', '${a.categoryName}', '${a.address}',
            ST_SetSRID(ST_MakePoint(${a.longitude}, ${a.latitude}), 4326), ${a.latitude}, ${a.longitude},
            0.0, 0, '["SMALL", "MEDIUM", "LARGE"]', true);
    `
  );
  console.log(`[e2e] ${E2E_DB} reset and seeded (places: ${p.name}, ${h.name}, ${r.name}, ${st.name}, 추천 ${SEED_RECOMMEND_PLACES.length}곳, 지역 ${a.name})`);
}
