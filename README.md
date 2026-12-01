# GymFox | Proyecto académico
Java 17, Maven 3.9+, MySQL 8, Python 3 y SWI-Prolog en PATH. Ejecutar desde la raíz. Aplicación local de administración, no pasarela de pagos ni sistema de producción.

1. En MySQL Workbench: `CREATE DATABASE IF NOT EXISTS gymfox CHARACTER SET utf8mb4;`
2. PowerShell: `$env:DB_USER="root"` y `$env:DB_PASSWORD="tu_clave"` (vacía si corresponde). Configurar `$env:ADMIN_PASSWORD="una_clave_segura"` para cambiar la clave de demostración.
3. Verificar `java -version`, `mvn -version`, `python --version`, `swipl --version`. Si Python se llama python3, configurar PYTHON. PROLOG permite indicar la ruta del ejecutable.
4. `mvn spring-boot:run` y abrir http://localhost:8082. Usuario admin, clave inicial GymFox2026! (si no se configuró otra).
5. Crear socio activo, registrar pago, validar acceso, consultar reporte del mes actual. Dar de baja al socio y comprobar acceso denegado.

Pruebas: `cd paradigmas; python -m unittest -v`; `swipl -q -s reglas.pl -g "acceso(activo,vigente),acceso(inactivo,vigente),halt"`. Volver a la raíz antes de iniciar Java.

GitHub: crear repositorio vacío propio; `git init`, `git add .`, `git commit -m "GymFox inicial"`, `git branch -M main`, `git remote add origin URL_DE_TU_REPOSITORIO`, `git push -u origin main`. No subir claves ni datos personales reales. Compartir URL real del repositorio.

Alcance: administrador único configurable, catálogo inicial de planes, CRUD de socios con baja lógica, pagos registrados manualmente, vigencia acumulable, control de acceso y reporte mensual. No incluye autoservicio de socios, cobro bancario ni integración con torniquetes. Validación integral pendiente en entorno local.
