import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import MyReportsPage from './MyReportsPage.vue';

const pushMock = vi.fn();
vi.mock('vue-router', () => ({ useRouter: () => ({ push: pushMock }) }));
vi.mock('@/api/apiClient', () => ({
  default: { get: vi.fn() },
  extractErrorMessage: (err: any, fallback: string) => err?.response?.data?.error || fallback,
}));
import apiClient from '@/api/apiClient';

const report = (overrides: Record<string, unknown>) => ({
  id: 'r1',
  placeId: 'place-1',
  placeName: '멍멍 카페',
  type: 'POLICY',
  proposed: {},
  description: null,
  status: 'PENDING',
  rejectReason: null,
  createdAt: '2026-12-16T10:00:00+09:00',
  processedAt: null,
  ...overrides,
});

describe('MyReportsPage (TSK-FE-043)', () => {
  beforeEach(() => {
    pushMock.mockClear();
    (apiClient.get as any).mockReset();
  });

  it('상태(확인 중·반영됨·반영 안 됨)와 제보 값, 반영하지 않은 이유를 보여 주고 누르면 장소로', async () => {
    (apiClient.get as any).mockResolvedValue({
      data: {
        success: true,
        data: [
          report({ id: 'r1', proposed: { allowedSizes: ['SMALL', 'MEDIUM'], indoorAllowed: true } }),
          report({ id: 'r2', type: 'INFO', proposed: { phone: '031-111-2222' }, status: 'APPROVED', processedAt: '2026-12-17T10:00:00+09:00' }),
          report({ id: 'r3', type: 'CLOSED', status: 'REJECTED', rejectReason: '영업 중이에요.', placeId: 'place-3' }),
        ],
      },
    });
    const wrapper = mount(MyReportsPage);
    await flushPromises();

    expect(apiClient.get).toHaveBeenCalledWith('/users/me/reports');
    const statuses = wrapper.findAll('[data-testid="my-report-status"]').map((s) => s.text());
    expect(statuses).toEqual(['확인 중', '반영됨', '반영 안 됨']);
    expect(wrapper.text()).toContain('허용 크기: 소형·중형');
    expect(wrapper.text()).toContain('전화: 031-111-2222');
    expect(wrapper.find('[data-testid="my-report-reason"]').text()).toContain('영업 중이에요.');

    await wrapper.findAll('[data-testid="my-report"]')[2].trigger('click');
    expect(pushMock).toHaveBeenCalledWith({ name: 'PlaceDetail', params: { id: 'place-3' } });
  });

  it('제보가 없으면 빈 화면 안내', async () => {
    (apiClient.get as any).mockResolvedValue({ data: { success: true, data: [] } });
    const wrapper = mount(MyReportsPage);
    await flushPromises();

    expect(wrapper.text()).toContain('아직 보낸 제보가 없어요.');
  });
});
