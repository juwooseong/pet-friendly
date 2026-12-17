import { act, renderHook, waitFor } from '@testing-library/react-native';
import { setTokenProvider } from '@/api/client';
import { toQuery, usePlaceSearch, type SearchFilters } from '@/places/usePlaceSearch';
import { place } from '../test-utils/places';

const base: SearchFilters = {
  keyword: '',
  category: null,
  sizeCategory: null,
  sizeVerifiedOnly: false,
  coords: null,
  radiusKm: 3,
};

const page = (ids: string[], pageNo: number, hasNext: boolean, total = 99) => ({
  ok: true,
  status: 200,
  json: async () => ({
    success: true,
    data: { content: ids.map((id) => place({ id })), page: pageNo, size: 20, totalElements: total, totalPages: 5, hasNext },
    error: null,
  }),
});

const queryOf = (call: unknown[]) => Object.fromEntries(new URL(String(call[0])).searchParams);

describe('장소 검색 (TSK-APP-003)', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    setTokenProvider(() => null);
  });

  test('조건 → 요청: 동물병원·미용이면 크기 조건을 빼고, 위치가 있을 때만 반경', () => {
    expect(toQuery({ ...base, keyword: ' 카페 ', sizeCategory: 'SMALL', sizeVerifiedOnly: true }, 0)).toMatchObject({
      keyword: '카페',
      sizeCategory: 'SMALL',
      sizeVerifiedOnly: true,
      radiusKm: null,
    });
    expect(toQuery({ ...base, category: 'HOSPITAL', sizeCategory: 'SMALL', sizeVerifiedOnly: true }, 0)).toMatchObject({
      sizeCategory: null,
      sizeVerifiedOnly: null,
    });
    expect(toQuery({ ...base, coords: { latitude: 37.5, longitude: 127 }, radiusKm: 5 }, 2)).toMatchObject({
      latitude: 37.5,
      longitude: 127,
      radiusKm: 5,
      page: 2,
    });
  });

  test('끝에 닿으면 다음 쪽을 붙이고(겹친 장소는 한 번만), 마지막 쪽이면 더 부르지 않는다', async () => {
    fetchMock.mockResolvedValueOnce(page(['a', 'b'], 0, true)).mockResolvedValueOnce(page(['b', 'c'], 1, false));
    const { result } = await renderHook(() => usePlaceSearch(base));

    await waitFor(() => expect(result.current.places.map((p) => p.id)).toEqual(['a', 'b']));
    await act(() => result.current.loadMore());
    expect(result.current.places.map((p) => p.id)).toEqual(['a', 'b', 'c']);
    expect(queryOf(fetchMock.mock.calls[1])).toMatchObject({ page: '1', size: '20' });

    await act(() => result.current.loadMore());
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  test('조건이 바뀌면 처음부터, 늦게 온 이전 조건의 응답은 버린다', async () => {
    let resolveOld: (value: unknown) => void = () => {};
    fetchMock
      .mockImplementationOnce(() => new Promise((resolve) => (resolveOld = resolve)))
      .mockResolvedValueOnce(page(['cafe-1'], 0, false, 1));

    const { result, rerender } = await renderHook((filters: SearchFilters) => usePlaceSearch(filters), {
      initialProps: base,
    });
    expect(result.current.loading).toBe(true);

    await rerender({ ...base, category: 'CAFE' });
    await waitFor(() => expect(result.current.places.map((p) => p.id)).toEqual(['cafe-1']));
    expect(queryOf(fetchMock.mock.calls[1])).toMatchObject({ category: 'CAFE', page: '0' });

    await act(async () => resolveOld(page(['old'], 0, true)));
    expect(result.current.places.map((p) => p.id)).toEqual(['cafe-1']);
    expect(result.current.total).toBe(1);
  });

  test('실패하면 오류 문구, 다시 시도하면 다시 부른다', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Network request failed')).mockResolvedValueOnce(page(['a'], 0, false));
    const { result } = await renderHook(() => usePlaceSearch(base));

    await waitFor(() => expect(result.current.error).toContain('서버에 연결할 수 없어요'));
    await act(async () => result.current.retry());
    await waitFor(() => expect(result.current.places).toHaveLength(1));
    expect(result.current.error).toBeNull();
  });

  test('enabled=false(위치 찾는 중)면 부르지 않는다', async () => {
    await renderHook(() => usePlaceSearch(base, false));
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
