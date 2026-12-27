# Integridad automática

Comprueba al encender, y luego cada 6 horas, que [Tricky Store](https://github.com/5ec1cff/TrickyStore) siga usando el chip seguro (TEE) del propio teléfono para Play Store, los servicios de Google y Claude. Módulo de KernelSU (`integridad_auto`).

Si falta alguna de esas apps en `target.txt`, la vuelve a poner. No incluye, descarga ni borra ningún `keybox.xml`; si encuentra uno, solo lo anota en `registro.log`.

## Apagar

Desactívalo en KernelSU Next y reinicia.
