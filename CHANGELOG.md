# Changelog

## [0.4.0](https://github.com/flashpi1/flashpi-java/compare/v0.3.1...v0.4.0) (2026-12-30)


### Features

* links to ask an issuer's holder for the signature, and the events before it expires ([759cdae](https://github.com/flashpi1/flashpi-java/commit/759cdae3e4d01d26bdab3a2f7ee0ba4b8f1d082e))
* links to ask an issuer's holder for the signature, and the events before it expires ([39df994](https://github.com/flashpi1/flashpi-java/commit/39df99419500bb54c1d4c75c3dde9c810d026373))

## [0.3.1](https://github.com/flashpi1/flashpi-java/compare/v0.3.0...v0.3.1) (2026-12-03)


### Bug fixes

* **models:** add the error codes of the SRI rules checked at issue ([5945328](https://github.com/flashpi1/flashpi-java/commit/5945328324f5e67e43a3bde8efa1058a4a50bb28))
* **models:** the error codes of the SRI rules checked at issue ([1341823](https://github.com/flashpi1/flashpi-java/commit/1341823bd90820dddb7ff2628155519d7d105583))

## [0.3.0](https://github.com/flashpi1/flashpi-java/compare/v0.2.3...v0.3.0) (2026-12-03)


### Features

* bulk exports and certificate deletion ([5cfe73a](https://github.com/flashpi1/flashpi-java/commit/5cfe73a1f368e491787561b8e2ef9d964073b723))
* **certificates:** delete a certificate ([149d7e7](https://github.com/flashpi1/flashpi-java/commit/149d7e775c49ce295c56cd4cd970449f02347a28))
* **exports:** export an issuer's documents in bulk ([f010cb7](https://github.com/flashpi1/flashpi-java/commit/f010cb71bc589542476c86925d79511d5c482153))

## [0.2.3](https://github.com/flashpi1/flashpi-java/compare/v0.2.2...v0.2.3) (2026-12-01)


### Bug fixes

* **models:** add the billing error codes insufficient_credits and credits_frozen ([60638d8](https://github.com/flashpi1/flashpi-java/commit/60638d87d7a6e6c2706f31a385f11ccc79672eb6))
* **models:** add the billing error codes insufficient_credits and credits_frozen ([0169102](https://github.com/flashpi1/flashpi-java/commit/0169102996283267f1f85283338f4dab8a43fbaf))

## [0.2.2](https://github.com/flashpi1/flashpi-java/compare/v0.2.1...v0.2.2) (2026-12-01)


### Bug fixes

* **models:** sync the API contract of 2026-12-01 ([6fb67b6](https://github.com/flashpi1/flashpi-java/commit/6fb67b65f9c54e430c98492209fddf20146c9f3d))

## [0.2.1](https://github.com/flashpi1/flashpi-java/compare/v0.2.0...v0.2.1) (2026-11-25)


### Bug fixes

* **models:** read certificate warnings and the API's new codes ([8c1d665](https://github.com/flashpi1/flashpi-java/commit/8c1d665e036ffd1970edf9d0061ba21f3a6edcf8))

## [0.2.0](https://github.com/flashpi1/flashpi-java/compare/v0.1.0...v0.2.0) (2026-11-18)


### Features

* **models:** let the last payment leave out its amount ([3acf712](https://github.com/flashpi1/flashpi-java/commit/3acf7128d345c2d4382c07920105f9b1575d4585))


### Dependencies

* Bump com.fasterxml.jackson.core:jackson-databind ([44d40bc](https://github.com/flashpi1/flashpi-java/commit/44d40bc5d6bcf704cf22597b50232d741ed62bfc))

## 0.1.0 (2026-11-14)


### Features

* add the client, the request engine and every operation ([2775616](https://github.com/flashpi1/flashpi-java/commit/2775616e805deee111c60b43c6350694058d1959))
* generate the models from the OpenAPI contract ([907d9c1](https://github.com/flashpi1/flashpi-java/commit/907d9c1d4392bcc4fd4b92e9d384ade6a00918c4))


### Bug fixes

* never turn contract text into code, and pin the shared enums ([7e76dde](https://github.com/flashpi1/flashpi-java/commit/7e76dde4d140947dad2e3337d9c5a14faf2b96c7))
* read answers leniently and keep models whole with any Jackson 2 mapper ([d73ca84](https://github.com/flashpi1/flashpi-java/commit/d73ca84b03539310d9b3cc24bc9ca055172267ec))
* refuse header values outside ASCII before sending ([61901a0](https://github.com/flashpi1/flashpi-java/commit/61901a0b2e672b1eac75299c5a70bad71ea35e64))
* type every failure of a call and keep its key ([35a92eb](https://github.com/flashpi1/flashpi-java/commit/35a92eb21725ba2dc2c4db4f2f4b1ba82cb4c0b4))
