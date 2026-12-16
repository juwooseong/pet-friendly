# ---- 1단계: Vue 빌드 ----
# package-lock.json이 로컬 npm 11(Node 24)로 생성되어 있어 같은 메이저 버전을 사용한다.
FROM node:24-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# Kakao 지도 키는 빌드 시점에 번들에 들어가므로 build arg로 받는다.
ARG VITE_KAKAO_MAP_APP_KEY
ENV VITE_KAKAO_MAP_APP_KEY=$VITE_KAKAO_MAP_APP_KEY
# 공유 미리보기(og:url·og:image)와 같은 사이트 주소. 운영 compose가 https://SITE_DOMAIN을 넘긴다.
# 빈 값이 .env.production의 기본값(로컬 Docker용 localtest.me)을 덮지 않도록 값이 있을 때만 넘긴다.
ARG VITE_SITE_URL
RUN if [ -z "$VITE_SITE_URL" ]; then unset VITE_SITE_URL; fi && npm run build

# ---- 2단계: Nginx로 정적 파일 제공 + /api 프록시 ----
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
