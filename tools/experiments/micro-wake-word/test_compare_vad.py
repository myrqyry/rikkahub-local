import unittest
from compare_vad import merged_duration

class ComparisonTests(unittest.TestCase):
    def test_union_not_sum(self):
        self.assertEqual(merged_duration([(8000,16000),(0,12000)],16000),1.0)
        self.assertEqual(merged_duration([],16000),0.0)
    def test_invalid_span(self):
        with self.assertRaises(ValueError):
            merged_duration([(0,16001)],16000)
        with self.assertRaises(ValueError):
            merged_duration([(10,5)],16000)

if __name__=="__main__": unittest.main()
