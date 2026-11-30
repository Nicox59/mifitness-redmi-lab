# Linterna Verde Reactor

Esfera de 390 × 450 para el **Redmi Watch 6 Active**. El anillo proyecta tres paneles para pasos, calorías activas y batería. La hora y la fecha se mantienen en el centro y el reloj actualiza los valores de los paneles.

![Vista previa de Linterna Verde Reactor con valores de ejemplo](images/preview.png)

- [Archivo para instalar, ID 10935](output/Linterna-Verde-Reactor-10935.face)
- [Proyecto editable para EasyFace 4.51](Linterna-Verde-Reactor.fprj)
- [Instalación con Esferas Redmi](../../docs/INSTALAR-ESFERA.md)

El perfil de EasyFace es el `66590`. El panel central usa la fuente **Active Calorie** (`823` en el proyecto y `109` en el paquete compilado). La vista previa usa valores de ejemplo.

Abre el proyecto con la carpeta `images/` al lado del archivo `.fprj`. EasyFace genera un ID del rango de diseño. Si recompilas, abre el archivo generado en Esferas Redmi y usa **Convertir ID** para asignarle un ID libre que admita el reloj. La edición original usa el ID `10934`.

Desde la raíz del repositorio puedes verificar el binario de Reactor con este comando.

```powershell
python -X utf8 herramientas/check_face.py esferas/linterna-verde-reactor/output/Linterna-Verde-Reactor-10935.face --id 10935 --calorias
```
