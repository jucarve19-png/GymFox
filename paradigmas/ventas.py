import sys, json
from decimal import Decimal
from functools import reduce

def resumen(pagos):
    valores = tuple(map(lambda p: Decimal(str(p)), pagos))
    total = reduce(lambda a,b:a+b, valores, Decimal('0'))
    return {'total': str(total.quantize(Decimal('0.01'))), 'cantidad':len(valores), 'promedio':str((total/len(valores) if valores else Decimal(0)).quantize(Decimal('0.01')))}

def importe(precio, descuento):
    return (Decimal(precio)*(1-Decimal(descuento)/100)).quantize(Decimal('0.01'))

if __name__ == '__main__':
    if sys.argv[1]=='importe': print(importe(sys.argv[2],sys.argv[3]))
    else: print(json.dumps(resumen(sys.argv[2:])))
