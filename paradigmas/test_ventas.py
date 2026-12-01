import unittest
from ventas import resumen, importe
class TestVentas(unittest.TestCase):
    def test_total(self): self.assertEqual(resumen(['99','249'])['total'],'348.00')
    def test_vacio(self): self.assertEqual(resumen([])['promedio'],'0.00')
    def test_descuento(self): self.assertEqual(str(importe('100','10')),'90.00')
if __name__=='__main__': unittest.main()
